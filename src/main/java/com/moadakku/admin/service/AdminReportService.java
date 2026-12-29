package com.moadakku.admin.service;

import com.moadakku.admin.dto.*;
import com.moadakku.chat.entity.Chat;
import com.moadakku.chat.entity.ChatMsg;
import com.moadakku.chat.repository.ChatMsgRepository;
import com.moadakku.chat.repository.ChatRepository;
import com.moadakku.comment.entity.Comment;
import com.moadakku.comment.repository.CommentRepository;
import com.moadakku.post.entity.Post;
import com.moadakku.post.repository.PostRepository;
import com.moadakku.product.entity.Product;
import com.moadakku.product.repository.ProductRepository;
import com.moadakku.report.entity.Report;
import com.moadakku.report.enums.ReportAction;
import com.moadakku.report.enums.ReportStatus;
import com.moadakku.report.enums.ReportTargetType;
import com.moadakku.report.repository.ReportRepository;
import com.moadakku.user.entity.User;
import com.moadakku.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminReportService {

    private final ReportRepository reportRepository;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final ChatMsgRepository chatMsgRepository;
    private final UserRepository userRepository;
    private final EntityManager entityManager;
    private final ChatRepository chatRepository;
    private final ProductRepository productRepository;

    public Page<AdminReportResponse> getReports(ReportTargetType targetType, ReportStatus status, int page, int size) {
        // page=-1, size=0처럼 잘못된 값이면 PageRequest가 예외를 던져 500이 나므로 쓸 수 있는 범위로 맞춘다
        // (다른 관리자 목록과 같은 규칙: 페이지 0 이상, 크기 1~100)
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return reportRepository.findForAdmin(targetType, status, pageable)
            .map(AdminReportResponse::from);
    }

    public AdminReportDetailResponse getReport(Integer reportId) {
        Report r = reportRepository.findById(reportId).orElseThrow(this::notFound);
        long pending = reportRepository.countByTargetTypeAndTargetIdAndStatus(
            r.getTargetType(), r.getTargetId(), ReportStatus.PENDING);
        return new AdminReportDetailResponse(AdminReportResponse.from(r), r.getContent(), r.getMemo(),
            r.getHandledAt(), findTarget(r.getTargetType(), r.getTargetId()), pending);
    }

    // 신고 처리: 신고 상태 + 대상 상태 + 같은 대상의 다른 대기 신고를 한 트랜잭션에서 바꾼다
    @Transactional
    public AdminReportHandleResponse handle(Integer reportId, AdminReportHandleRequest request, Integer adminId) {
        // 1. 어떤 대상인지만 먼저 확인한다 (잠그지 않음)
        Report report = reportRepository.findById(reportId).orElseThrow(this::notFound);

        // 2. 대상 행을 먼저 잠근다. 같은 대상을 처리하는 관리자들은 여기서 한 줄로 선다 (잠금 순서: 대상 → 신고)
        TargetActions target = lockTarget(report.getTargetType(), report.getTargetId());

        // 3. 신고를 잠그면서 DB의 최신 상태로 다시 읽는다. 다른 관리자가 방금 함께 처리했으면 여기서 걸러진다
        entityManager.refresh(report, LockModeType.PESSIMISTIC_WRITE);
        if (!report.isPending()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 처리된 신고입니다.");
        }

        if (request.getAction() == ReportAction.HIDE) {
            if ("DELETED".equals(target.status())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 삭제된 대상은 숨길 수 없습니다.");
            }
            target.hide().run();
            target.afterChange().run();
        } else if (request.getAction() == ReportAction.DELETE) {
            target.delete().run();
            target.afterChange().run();
        }

        User admin = userRepository.getReferenceById(adminId);
        String memo = (request.getMemo() == null || request.getMemo().isBlank()) ? null : request.getMemo().strip();
        report.handle(request.getAction(), admin, memo);

        reportRepository.handlePendingOfSameTarget(report.getTargetType(), report.getTargetId(), report.getId(),
            ReportStatus.PENDING, report.getStatus(), admin, memo, report.getHandledAt());

        return AdminReportHandleResponse.from(report);
    }


    // 대상의 현재 상태, 숨김·삭제 동작, 변경 후 할 일(채팅: 마지막 메시지 다시 계산)
    private record TargetActions(String status, Runnable hide, Runnable delete, Runnable afterChange) {}

    // 대상을 잠그면서 읽기
    private TargetActions lockTarget(ReportTargetType type, Integer targetId) {
        return switch (type) {
            case POST -> {
                Post p = lock(Post.class, targetId);
                yield new TargetActions(p.getStatus().name(), p::hide, p::delete, () -> {});
            }
            case COMMENT -> {
                Comment c = lock(Comment.class, targetId);
                yield new TargetActions(c.getStatus().name(), c::hide, c::delete, () -> {});
            }
            case CHAT_MSG -> {
                // 1) 메시지가 속한 채팅방 id만 먼저 조회
                Integer chatId = entityManager.createQuery(
                        "select m.chat.id from ChatMsg m where m.id = :id", Integer.class)
                    .setParameter("id", targetId)
                    .getResultStream().findFirst()
                    .orElseThrow(this::targetNotFound);

                // 2) 채팅방을 먼저 잠근다. (잠금 순서: 채팅방 → 메시지 → 신고)
                lock(Chat.class, chatId);

                // 3) 그다음 메시지를 잠그면서 읽는다
                ChatMsg m = lock(ChatMsg.class, targetId);
                yield new TargetActions(m.getStatus().name(), m::hide, m::delete,
                    () -> chatRepository.refreshLastMessage(chatId));
            }
            case PRODUCT -> {
                // 문구는 회원 문구함에서 쓰고 있을 수 있어 삭제도 숨김으로 처리한다 (FUNC-ADMIN-009)
                Product product = lock(Product.class, targetId);
                yield new TargetActions(product.getStatus().name(), product::hide, product::hide, () -> {});
            }
        };
    }

    private <T> T lock(Class<T> type, Integer id) {
        T entity = entityManager.find(type, id, LockModeType.PESSIMISTIC_WRITE);
        if (entity == null) throw targetNotFound();
        return entity;
    }

    // 검토 화면용 대상 정보
    private AdminReportTarget findTarget(ReportTargetType type, Integer targetId) {
        return switch (type) {
            case POST -> postRepository.findById(targetId)
                .map(p -> new AdminReportTarget(true, p.getUser().getNickname(), p.getContent(),
                    p.getStatus().name(), "/posts/" + p.getId()))
                .orElseGet(AdminReportTarget::missing);
            case COMMENT -> commentRepository.findById(targetId)
                .map(c -> new AdminReportTarget(true, c.getUser().getNickname(), c.getContent(),
                    c.getStatus().name(), "/posts/" + c.getPost().getId()))
                .orElseGet(AdminReportTarget::missing);
            case CHAT_MSG -> chatMsgRepository.findById(targetId)
                .map(m -> new AdminReportTarget(true, m.getSender().getNickname(), m.getContent(),
                    m.getStatus().name(), null))   // 관리자는 채팅방에 들어갈 수 없어서 원문만 보여 준다
                .orElseGet(AdminReportTarget::missing);
            case PRODUCT -> productRepository.findById(targetId)
                .map(p -> new AdminReportTarget(true, registerNickname(p.getRegisterId()),
                    p.getArtistName() == null ? p.getName() : p.getName() + " · " + p.getArtistName(),
                    p.getStatus().name(), "/products/" + p.getId()))
                .orElseGet(AdminReportTarget::missing);
        };
    }

    private String registerNickname(Integer registerId) {
        return registerId == null ? "관리자 등록" : userRepository.findById(registerId)
            .map(User::getNickname).orElse("알 수 없음");
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "신고가 존재하지 않습니다.");
    }

    private ResponseStatusException targetNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "신고 대상이 존재하지 않습니다.");
    }
}

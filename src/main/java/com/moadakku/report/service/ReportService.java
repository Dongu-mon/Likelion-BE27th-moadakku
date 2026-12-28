package com.moadakku.report.service;
import com.moadakku.chat.entity.ChatMsg;
import com.moadakku.chat.enums.ChatMsgStatus;
import com.moadakku.chat.repository.ChatMsgRepository;
import com.moadakku.comment.entity.Comment;
import com.moadakku.comment.enums.CommentStatus;
import com.moadakku.comment.repository.CommentRepository;
import com.moadakku.post.entity.Post;
import com.moadakku.post.enums.PostStatus;
import com.moadakku.post.repository.PostRepository;
import com.moadakku.product.entity.Product;
import com.moadakku.product.enums.ProductSource;
import com.moadakku.product.enums.ProductStatus;
import com.moadakku.product.repository.ProductRepository;
import com.moadakku.report.dto.ReportCreateRequestDto;
import com.moadakku.report.dto.ReportTarget;
import com.moadakku.report.entity.Report;
import com.moadakku.report.enums.ReportReasonType;
import com.moadakku.report.enums.ReportTargetType;
import com.moadakku.report.repository.ReportRepository;
import com.moadakku.sns.exception.BlockedUserException;
import com.moadakku.sns.repository.BlockRepository;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private static final int PREVIEW_LENGTH = 60;

    private final ReportRepository reportRepository;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final ChatMsgRepository chatMsgRepository;
    private final UserRepository userRepository;
    private final BlockRepository blockRepository;
    private final ProductRepository productRepository;

    // 신고 접수 (작품/댓글/채팅 공통)
    @Transactional
    public Report report(ReportTargetType type, Integer targetId,
                         ReportCreateRequestDto dto, Integer userId) {
        ReportTarget target = getTarget(type, targetId, userId);

        if (target.ownerId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "본인이 작성한 글은 신고할 수 없습니다.");
        }

        String content = normalize(dto.getContent());
        if (dto.getReason() == ReportReasonType.ETC && content == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "기타 사유는 내용을 입력해 주세요.");
        }

        if (reportRepository.existsByReporter_IdAndTargetTypeAndTargetId(userId, type, targetId)) {
            throw duplicated();
        }

        User reporter = userRepository.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회원이 존재하지 않습니다."));

        try {
            // 같은 회원이 동시에 두 번 눌러 exists 검사를 둘 다 통과해도 DB UNIQUE 제약이 막아줌
            return reportRepository.saveAndFlush(
                new Report(type, targetId, dto.getReason(), content, reporter));
        } catch (DataIntegrityViolationException e) {
            throw duplicated();
        }
    }

    // 신고 대상 확인: 존재하는지,공개 상태인지,접근 권한이 있는지를 검사하고 화면에 필요한 정보를 모은다
    public ReportTarget getTarget(ReportTargetType type, Integer targetId, Integer userId) {
        return switch (type) {
            case POST -> postTarget(targetId, userId);
            case COMMENT -> commentTarget(targetId, userId);
            case CHAT_MSG -> chatMsgTarget(targetId, userId);
            case PRODUCT -> productTarget(targetId);
        };
    }

    // 회원이 등록해 공개 중인 문구만 신고할 수 있다. 크롤링·관리자 등록 문구는 등록한 회원이 없어 대상이 아니다
    private ReportTarget productTarget(Integer productId) {
        Product product = productRepository.findById(productId)
            .filter(p -> p.getStatus() == ProductStatus.ACTIVE && p.getSource() == ProductSource.USER
                && p.getRegisterId() != null)
            .orElseThrow(this::notFound);
        String name = product.getArtistName() == null ? product.getName()
            : product.getName() + " · " + product.getArtistName();
        return new ReportTarget(ReportTargetType.PRODUCT, productId, product.getRegisterId(),
            preview(name), "/products/" + productId);
    }

    private ReportTarget postTarget(Integer postId, Integer userId) {
        Post post = postRepository.findByIdAndStatusAndUser_Status(postId, PostStatus.ACTIVE, UserStatus.ACTIVE)
            .orElseThrow(this::notFound);
        validateNotBlocked(post.getUser(), userId);
        return new ReportTarget(ReportTargetType.POST, postId, post.getUser().getId(),
            preview(post.getContent()), "/posts/" + postId);
    }

    private ReportTarget commentTarget(Integer commentId, Integer userId) {
        Comment comment = commentRepository
            .findByIdAndStatusAndPost_Status(commentId, CommentStatus.ACTIVE, PostStatus.ACTIVE)
            .orElseThrow(this::notFound);
        validateNotBlocked(comment.getPost().getUser(), userId);
        validateNotBlocked(comment.getUser(), userId);
        return new ReportTarget(ReportTargetType.COMMENT, commentId, comment.getUser().getId(),
            preview(comment.getContent()), "/posts/" + comment.getPost().getId());
    }

    private ReportTarget chatMsgTarget(Integer messageId, Integer userId) {
        ChatMsg msg = chatMsgRepository.findById(messageId)
            .filter(m -> m.getStatus() == ChatMsgStatus.ACTIVE)
            .orElseThrow(this::notFound);
        // 해당 채팅방에 참여한 회원만 신고할 수 있음
        if (!msg.getChat().hasMember(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "참여한 채팅의 메시지만 신고할 수 있습니다.");
        }
        return new ReportTarget(ReportTargetType.CHAT_MSG, messageId, msg.getSender().getId(),
            preview(msg.getContent()), "/chats/" + msg.getChat().getId());
    }

    private void validateNotBlocked(User other, Integer userId) {
        if (blockRepository.existsBetween(userId, other.getId())) {
            throw new BlockedUserException(other.getId());
        }
    }

    private String preview(String text) {
        if (text == null || text.isBlank()) return "(내용 없음)";
        String oneLine = text.strip().replaceAll("\\s+", " ");
        return oneLine.length() <= PREVIEW_LENGTH ? oneLine : oneLine.substring(0, PREVIEW_LENGTH) + "…";
    }

    private String normalize(String content) {
        return (content == null || content.isBlank()) ? null : content.strip();
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "신고 대상이 존재하지 않습니다.");
    }

    private ResponseStatusException duplicated() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "이미 신고한 대상입니다.");
    }
}

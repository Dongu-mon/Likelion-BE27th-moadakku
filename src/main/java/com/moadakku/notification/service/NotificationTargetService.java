package com.moadakku.notification.service;

import com.moadakku.comment.enums.CommentStatus;
import com.moadakku.comment.repository.CommentRepository;
import com.moadakku.notification.entity.Notification;
import com.moadakku.notification.enums.NotificationSourceType;
import com.moadakku.notification.enums.NotificationTypeCode;
import com.moadakku.notification.repository.NotificationRepository;
import com.moadakku.post.enums.PostStatus;
import com.moadakku.post.repository.PostRepository;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

// 알림을 눌렀을 때 이동할 화면 주소를 찾는다
@Service
@Transactional(readOnly = true)
public class NotificationTargetService {

    private final NotificationRepository notificationRepository;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;

    public NotificationTargetService(NotificationRepository notificationRepository, PostRepository postRepository,
                                     CommentRepository commentRepository, UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.postRepository = postRepository;
        this.commentRepository = commentRepository;
        this.userRepository = userRepository;
    }

    // 작품이나 댓글이 지워졌으면 비어 있는 값을 돌려준다. 내 알림이 아니면 404
    public Optional<String> findTargetPath(Integer notificationId, Integer userId) {
        Notification notification = notificationRepository.findByIdAndReceiverId(notificationId, userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "알림이 존재하지 않습니다."));

        NotificationSourceType sourceType = notification.getNotificationType().getSourceType();
        Integer sourceId = notification.getSourceId();

        // 구독 알림은 발생지가 없다. 구독 관리 화면이 생기면 주소를 바꾼다
        if (sourceType == null) {
            return Optional.of("/plus");
        }
        return switch (sourceType) {
            case POST -> findPostPath(sourceId);
            // 댓글 알림에는 댓글 ID만 있어서 어느 작품의 댓글인지 찾아야 한다
            case COMMENT -> commentRepository
                .findByIdAndStatusAndPost_Status(sourceId, CommentStatus.ACTIVE, PostStatus.ACTIVE)
                .flatMap(comment -> findPostPath(comment.getPost().getId()))
                .map(path -> path + "#comments");
            case USER -> userRepository.findById(sourceId)
                .filter(user -> user.getStatus() == UserStatus.ACTIVE)
                .map(user -> "/profile/" + user.getId());
            case PAYMENT -> Optional.of("/plus");
            case RECO_SESSION -> Optional.of(
                notification.getNotificationType().getCode() == NotificationTypeCode.WEEKLY_SLEEP_RECO
                    ? "/recommend/sleep" : "/recommend");
            // 채팅 화면이 아직 없어서 알림함에 머문다. 화면이 생기면 주소를 바꾼다
            case CHAT_ROOM -> Optional.of("/chats/" + sourceId);
        };
    }

    // 작품 상세와 같은 기준. 지워진 작품과 탈퇴·정지 회원의 작품은 열 수 없다
    private Optional<String> findPostPath(Integer postId) {
        return postRepository.findByIdAndStatusAndUser_Status(postId, PostStatus.ACTIVE, UserStatus.ACTIVE)
            .map(post -> "/posts/" + post.getId());
    }
}

package com.moadakku.chat.service;

import com.moadakku.chat.dto.ChatRoomOpenResult;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class ChatServiceTest {

    @Autowired
    private ChatService chatService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;


    @Test
    @DisplayName("누가 먼저 열어도 두 회원의 채팅방은 하나다")
    void openRoom() {
        User me = saveUser();
        User other = saveUser();

        ChatRoomOpenResult first = chatService.openRoom(other.getId(), me.getId());
        ChatRoomOpenResult second = chatService.openRoom(me.getId(), other.getId());

        assertThat(first.created()).isTrue();
        assertThat(second.created()).isFalse();
        assertThat(second.chatId()).isEqualTo(first.chatId());
    }

    @Test
    @DisplayName("나와는 채팅방을 열 수 없다")
    void openRoomWithMyself() {
        User me = saveUser();

        assertThatThrownBy(() -> chatService.openRoom(me.getId(), me.getId()))
            .isInstanceOf(ResponseStatusException.class);
    }

    private User saveUser() {
        String id = "test" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return userRepository.saveAndFlush(
            new User(id, "hash", id + "@example.com", id, SignupType.NORMAL));
    }

    @Test
    @DisplayName("메시지가 없는 방은 목록에 보이지 않는다")
    void emptyRoomIsHidden() {
        User me = saveUser();
        User other = saveUser();
        chatService.openRoom(me.getId(), other.getId());

        assertThat(chatService.getRooms(me.getId(), 0, 20)).isEmpty();
    }


    @Test
    @DisplayName("메시지를 보내면 저장되고 상대의 목록에도 보인다")
    void sendMessage() {
        User me = saveUser();
        User other = saveUser();
        Integer chatId = chatService.openRoom(me.getId(), other.getId()).chatId();

        var message = chatService.sendMessage(chatId, me.getId(), "  안녕!  ");
        entityManager.flush();
        entityManager.clear();   // 메모리에 남은 값 말고 DB에서 다시 읽게 한다

        assertThat(message.content()).isEqualTo("안녕!");
        var rooms = chatService.getRooms(other.getId(), 0, 20).getContent();
        assertThat(rooms).hasSize(1);
        assertThat(rooms.getFirst().lastMessage()).isEqualTo("안녕!");
        assertThat(rooms.getFirst().otherUser().userId()).isEqualTo(me.getId());
    }

    @Test
    @DisplayName("상대의 프로필 사진이 목록과 채팅방에 보이고 탈퇴하면 숨긴다")
    void otherUserProfileImage() {
        User me = saveUser();
        User other = saveUser();
        other.changeProfileImage("/uploads/profiles/other.png");
        Integer chatId = chatService.openRoom(other.getId(), me.getId()).chatId();
        chatService.sendMessage(chatId, me.getId(), "안녕");

        assertThat(chatService.getRooms(me.getId(), 0, 20).getContent().getFirst().otherUser().profileImageUrl())
            .isEqualTo("/uploads/profiles/other.png");
        assertThat(chatService.getRoom(chatId, me.getId()).otherUser().profileImageUrl())
            .isEqualTo("/uploads/profiles/other.png");

        other.withdraw();
        assertThat(chatService.getRoom(chatId, me.getId()).otherUser().profileImageUrl()).isNull();
    }

    @Test
    @DisplayName("참여자가 아니면 메시지를 보낼 수 없다")
    void sendMessageByStranger() {
        User me = saveUser();
        User other = saveUser();
        User stranger = saveUser();
        Integer chatId = chatService.openRoom(me.getId(), other.getId()).chatId();

        assertThatThrownBy(() -> chatService.sendMessage(chatId, stranger.getId(), "안녕"))
            .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    @DisplayName("차단하면 두 사람 모두 목록에서 방이 사라지고 대화를 볼 수 없다")
    void blockedRoomIsHidden() {
        User me = saveUser();
        User other = saveUser();
        Integer chatId = chatService.openRoom(me.getId(), other.getId()).chatId();
        chatService.sendMessage(chatId, me.getId(), "안녕");
        assertThat(chatService.getRooms(me.getId(), 0, 20)).hasSize(1);

        entityManager.persist(new com.moadakku.sns.entity.Block(me, other));
        entityManager.flush();

        assertThat(chatService.getRooms(me.getId(), 0, 20)).isEmpty();
        assertThat(chatService.getRooms(other.getId(), 0, 20)).isEmpty();
        assertThatThrownBy(() -> chatService.getMessages(chatId, me.getId(), null, 20))
            .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    @DisplayName("상대가 읽어야 읽음으로 바뀐다")
    void markAsRead() {
        User me = saveUser();
        User other = saveUser();
        Integer chatId = chatService.openRoom(me.getId(), other.getId()).chatId();
        chatService.sendMessage(chatId, me.getId(), "안녕");

        assertThat(chatService.markAsRead(chatId, me.getId())).isZero();       // 내가 열면 그대로
        assertThat(chatService.markAsRead(chatId, other.getId())).isEqualTo(1); // 상대가 열면 읽음

        entityManager.clear();
        var messages = chatService.getMessages(chatId, me.getId(), null, 20);
        assertThat(messages.items().getFirst().read()).isTrue();
    }
    @Test
    @DisplayName("최근 대화부터 조회하고, 이어서 이전 대화를 조회한다")
    void getMessages() {
        User me = saveUser();
        User other = saveUser();
        Integer chatId = chatService.openRoom(me.getId(), other.getId()).chatId();
        for (int i = 1; i <= 5; i++) {
            chatService.sendMessage(chatId, me.getId(), "메시지" + i);
        }

        // 최근 3개
        var latest = chatService.getMessages(chatId, other.getId(), null, 3);
        assertThat(latest.items()).extracting("content")
            .containsExactly("메시지3", "메시지4", "메시지5");

        // 그 이전 2개. 더 없으니 beforeMessageId는 null
        var previous = chatService.getMessages(chatId, other.getId(), latest.beforeMessageId(), 3);
        assertThat(previous.items()).extracting("content")
            .containsExactly("메시지1", "메시지2");
        assertThat(previous.beforeMessageId()).isNull();
    }
}

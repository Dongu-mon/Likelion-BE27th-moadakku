package com.moadakku.notification.support;

import com.moadakku.notification.dto.NotificationResponseDto;
import com.moadakku.notification.enums.NotificationSourceType;
import com.moadakku.notification.enums.NotificationTypeCode;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SsePublisherTest {

    private final SsePublisher publisher = new SsePublisher();
    private final NotificationResponseDto notification = new NotificationResponseDto(
        4, NotificationTypeCode.LIKE, NotificationSourceType.POST, 21, "좋아요", null, OffsetDateTime.now(), false);

    @Test
    void 접속_중이_아니면_아무_일도_없다() {
        assertThatCode(() -> publisher.send(1, notification)).doesNotThrowAnyException();
    }

    @Test
    void 끊긴_연결은_목록에서_빼고_나머지는_남긴다() {
        SseEmitter closed = publisher.connect(1);
        SseEmitter open = publisher.connect(1);
        closed.complete();

        publisher.send(1, notification);

        assertThat(connections().get(1)).containsExactly(open);
    }

    @Test
    void 마지막_연결까지_끊기면_회원도_지운다() {
        publisher.connect(1).complete();

        publisher.send(1, notification);

        assertThat(connections()).isEmpty();
    }

    @Test
    void 서버를_끌_때_모든_연결을_끝낸다() {
        SseEmitter emitter = publisher.connect(1);

        publisher.disconnectAll();

        assertThatThrownBy(() -> emitter.send("끝난 연결")).isInstanceOf(IllegalStateException.class);
    }

    @SuppressWarnings("unchecked")
    private Map<Integer, List<SseEmitter>> connections() {
        return (Map<Integer, List<SseEmitter>>) ReflectionTestUtils.getField(publisher, "emitters");
    }
}

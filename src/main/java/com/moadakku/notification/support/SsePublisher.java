package com.moadakku.notification.support;

import com.moadakku.notification.dto.NotificationResponseDto;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;


// 접속 중인 회원의 SSE 연결을 보관하고 새 알림을 보냄
@Component
public class SsePublisher {


    private static final long TIMEOUT = Duration.ofMinutes(30).toMillis();


    private final Map<Integer, List<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter connect(Integer userId) {
        SseEmitter emitter = new SseEmitter(TIMEOUT);
        // 탭을 닫거나 시간이 지나거나 오류가 나면 목록에서 뺀다
        emitter.onCompletion(() -> disconnect(userId, emitter));
        emitter.onTimeout(emitter::complete);
        emitter.onError(e -> disconnect(userId, emitter));

        emitters.compute(userId, (id, list) -> {
            List<SseEmitter> current = list == null ? new CopyOnWriteArrayList<>() : list;
            current.add(emitter);
            return current;
        });


        send(userId, emitter, SseEmitter.event().name("connect").data("connected"));
        return emitter;
    }


    public void send(Integer userId, NotificationResponseDto notification) {
        for (SseEmitter emitter : emitters.getOrDefault(userId, List.of())) {
            send(userId, emitter, SseEmitter.event()
                .id(String.valueOf(notification.notificationId()))
                .name(notification.type().name())
                .data(notification, MediaType.APPLICATION_JSON));
        }
    }


    @EventListener(ContextClosedEvent.class)
    public void disconnectAll() {
        emitters.values().forEach(list -> list.forEach(SseEmitter::complete));
    }


    private void send(Integer userId, SseEmitter emitter, SseEmitter.SseEventBuilder event) {
        try {
            emitter.send(event);
        } catch (IOException | IllegalStateException e) {

            disconnect(userId, emitter);
        }
    }

    private void disconnect(Integer userId, SseEmitter emitter) {
        emitters.computeIfPresent(userId, (id, list) -> {
            list.remove(emitter);
            return list.isEmpty() ? null : list;
        });
    }
}

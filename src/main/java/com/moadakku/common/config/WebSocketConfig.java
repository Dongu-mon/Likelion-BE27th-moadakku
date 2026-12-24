package com.moadakku.common.config;

import com.moadakku.common.security.StompDestinationInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

// 실시간 채팅(WebSocket + STOMP) 설정
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    // 연결 주소
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws/chat");
        registry.setPreserveReceiveOrder(true);   // 보낸 순서대로 처리
    }

    // 메시지가 오가는 주소
    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.setApplicationDestinationPrefixes("/app");   // 보내기: Controller로 전달
        registry.enableSimpleBroker("/queue");                // 받기: 구독한 회원에게 전달
        registry.setPreservePublishOrder(true);               // 순서대로 전달
    }

    // 들어오는 메시지는 문지기를 먼저 거친다
    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new StompDestinationInterceptor());
    }
}

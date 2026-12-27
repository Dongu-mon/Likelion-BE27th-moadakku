package com.moadakku.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

// @Scheduled를 붙인 메서드가 정해진 시각에 실행되게 한다
@Configuration
@EnableScheduling
public class SchedulingConfig {

    // 채팅(WebSocket)이 쓰는 스케줄러와 섞이지 않도록 따로 만든다.
    // @Scheduled는 이름이 taskScheduler인 빈을 찾아 쓰므로 메서드 이름을 바꾸면 안 된다.
    @Bean
    public ThreadPoolTaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);   // 결제가 오래 걸려도 다른 작업이 제시간에 실행되게 한다
        scheduler.setThreadNamePrefix("scheduler-");
        return scheduler;
    }
}

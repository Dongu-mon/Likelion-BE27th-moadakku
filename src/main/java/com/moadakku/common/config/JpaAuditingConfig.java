package com.moadakku.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

// 메인 클래스가 아닌 별도 설정에 두어, @WebMvcTest 같은 슬라이스 테스트에서 JPA 빈이 없어 실패하는 것을 막는다.
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
}

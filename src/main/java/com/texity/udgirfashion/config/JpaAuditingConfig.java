package com.texity.udgirfashion.config;

import com.texity.udgirfashion.common.security.CurrentUser;
import com.texity.udgirfashion.common.security.CurrentUserProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorAware")
public class JpaAuditingConfig {

    @Bean
    AuditorAware<Long> auditorAware(CurrentUserProvider users) {
        return () -> users.find().map(CurrentUser::userId);
    }
}

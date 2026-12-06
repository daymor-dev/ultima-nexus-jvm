/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.configuration.spring.auditing;

import java.util.Optional;

import org.springframework.data.domain.AuditorAware;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Default {@link AuditorAware} backed by Spring Security's
 * {@link SecurityContextHolder}.
 *
 * <p>
 * Returns {@link Authentication#getName()} of the currently
 * authenticated principal, or {@link Optional#empty()} when the
 * context holds no authentication, the authentication is
 * unauthenticated, or the principal is
 * {@link AnonymousAuthenticationToken anonymous}. Returning an
 * empty {@code Optional} causes Spring Data JPA to leave
 * {@code @CreatedBy} / {@code @LastModifiedBy} fields {@code null}
 * rather than writing a misleading placeholder.
 * </p>
 *
 * <p>
 * This class is package-private — it is wired by
 * {@link SpringSecurityAuditorAwareAutoConfig} when Spring Security is on the
 * classpath. Applications that need a different audit source
 * declare their own {@link AuditorAware} bean, which causes the
 * auto-configuration to back off.
 * </p>
 *
 * {@snippet :
 * // Wired automatically by SpringSecurityAuditorAwareAutoConfig when
 * // spring-security-core is on the classpath.
 * AuditorAware<String> auditor = new SpringSecurityAuditorAware();
 * auditor.getCurrentAuditor(); // e.g. Optional.of("alice@example.com")
 * }
 *
 * @author Malcolm Rozé
 * @see    AuditorAware
 * @see    SpringSecurityAuditorAwareAutoConfig
 * @since  0.9.0
 */
final class SpringSecurityAuditorAware implements AuditorAware<String> {

    @Override
    public Optional<String> getCurrentAuditor() {

        return Optional.ofNullable(SecurityContextHolder.getContext())
            .map(SecurityContext::getAuthentication)
            .filter(AuditedPrincipal::records)
            .map(Authentication::getName);
    }
}

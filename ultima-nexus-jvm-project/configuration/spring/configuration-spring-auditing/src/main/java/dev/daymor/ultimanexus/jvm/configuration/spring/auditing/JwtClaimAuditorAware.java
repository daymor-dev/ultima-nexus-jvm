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

import java.util.Objects;
import java.util.Optional;

import org.springframework.data.domain.AuditorAware;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * {@link AuditorAware} that reads a configured JWT claim from the
 * current authentication, falling back to
 * {@link Authentication#getName()} when the configured claim is
 * absent, blank, or the principal is not a {@link Jwt}.
 *
 * <p>
 * Wired by {@link SpringSecurityAuditorAwareAutoConfig} when the
 * {@code spring-security-oauth2-jose} module is on the classpath
 * <b>and</b> a non-blank
 * {@code ultima-nexus.security.auditor.claim} property is supplied.
 * In all other cases the framework uses the plain
 * {@link SpringSecurityAuditorAware}.
 * </p>
 *
 * {@snippet :
 * // Configured via application.yaml:
 * // ultima-nexus.security.auditor.claim: email
 * AuditorAware<String> auditor = new JwtClaimAuditorAware("email");
 * auditor.getCurrentAuditor(); // e.g. Optional.of("alice@example.com")
 * }
 *
 * @author Malcolm Rozé
 * @see    Jwt
 * @see    SpringSecurityAuditorAware
 * @see    SpringSecurityAuditorAwareAutoConfig
 * @since  0.9.0
 */
final class JwtClaimAuditorAware implements AuditorAware<String> {

    /** The JWT claim name to read; never blank. */
    private final String claim;

    JwtClaimAuditorAware(final String claim) {

        this.claim = Objects.requireNonNull(claim, "claim");

        if (claim.isBlank()) {

            throw new IllegalArgumentException("claim must not be blank");
        }
    }

    @Override
    public Optional<String> getCurrentAuditor() {

        return Optional.ofNullable(SecurityContextHolder.getContext())
            .map(SecurityContext::getAuthentication)
            .filter(AuditedPrincipal::records)
            .map(authentication -> JwtClaimNames.of(authentication, claim));
    }
}

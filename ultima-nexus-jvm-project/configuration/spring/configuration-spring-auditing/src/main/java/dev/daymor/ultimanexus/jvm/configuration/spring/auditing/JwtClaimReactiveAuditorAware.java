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

import org.springframework.data.domain.ReactiveAuditorAware;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import reactor.core.publisher.Mono;

/**
 * {@link ReactiveAuditorAware} that reads a configured JWT claim from the authentication in the Reactor context,
 * falling back to the authentication's name when the claim is absent, blank, or the principal is not a {@link Jwt}.
 *
 * <p>
 * The reactive counterpart of {@link JwtClaimAuditorAware}, wired under the same conditions.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveAuditorAware<String> auditor = new JwtClaimReactiveAuditorAware("email");
 *
 * Mono<String> author = auditor.getCurrentAuditor(); // e.g. "alice@example.com", or empty
 * }
 *
 * @author Malcolm Rozé
 * @see    JwtClaimAuditorAware
 * @see    SpringSecurityReactiveAuditorAwareAutoConfig
 * @since  0.9.0
 */
final class JwtClaimReactiveAuditorAware implements ReactiveAuditorAware<String> {

    /** The JWT claim name to read; never blank. */
    private final String claim;

    JwtClaimReactiveAuditorAware(final String claim) {

        this.claim = Objects.requireNonNull(claim, "claim");

        if (claim.isBlank()) {

            throw new IllegalArgumentException("claim must not be blank");
        }
    }

    @Override
    public Mono<String> getCurrentAuditor() {

        return ReactiveSecurityContextHolder.getContext()
            .flatMap(context -> Mono.justOrEmpty(context.getAuthentication()))
            .filter(AuditedPrincipal::records)
            .map(authentication -> JwtClaimNames.of(authentication, claim));
    }
}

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

import org.springframework.data.domain.ReactiveAuditorAware;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import reactor.core.publisher.Mono;

/**
 * Default {@link ReactiveAuditorAware} backed by Spring Security's {@link ReactiveSecurityContextHolder}.
 *
 * <p>
 * The reactive counterpart of {@link SpringSecurityAuditorAware}: the authenticated principal lives in the Reactor
 * context of the request's subscription, not in a thread-local, so it is read from there and is empty when the
 * write is not made inside a request (a message consumer, a scheduled job). The authentication's name is the author
 * unless it is unauthenticated or anonymous, which name nobody.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveAuditorAware<String> auditor = new SpringSecurityReactiveAuditorAware();
 *
 * Mono<String> author = auditor.getCurrentAuditor(); // e.g. "alice@example.com", or empty
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveAuditorAware
 * @see    SpringSecurityReactiveAuditorAwareAutoConfig
 * @since  0.9.0
 */
final class SpringSecurityReactiveAuditorAware implements ReactiveAuditorAware<String> {

    @Override
    public Mono<String> getCurrentAuditor() {

        return ReactiveSecurityContextHolder.getContext()
            .flatMap(context -> Mono.justOrEmpty(context.getAuthentication()))
            .filter(AuditedPrincipal::records)
            .map(Authentication::getName);
    }
}

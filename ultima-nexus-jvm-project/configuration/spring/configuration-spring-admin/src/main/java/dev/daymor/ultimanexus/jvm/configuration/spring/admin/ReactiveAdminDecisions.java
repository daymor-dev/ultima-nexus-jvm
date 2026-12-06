/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.configuration.spring.admin;

import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import reactor.core.publisher.Mono;

/**
 * Reads the caller of a reactive operator route from the reactive security context.
 *
 * <p>
 * WebFlux resolves only {@link java.security.Principal} itself, never its {@code Authentication} subtype, so the
 * caller is read from the context the security filter chain filled.
 * </p>
 *
 * {@snippet :
 *
 * Mono<AdminDecision> decision = ReactiveAdminDecisions.of("ROLE_OPERATOR");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveAdminDecisions {

    private ReactiveAdminDecisions() {

        // Not instantiable
    }

    /**
     * Decides for the current caller.
     *
     * @param  authority the authority the route group requires.
     * @return           the decision, {@link AdminDecision#UNAUTHENTICATED} when no context exists.
     */
    static Mono<AdminDecision> of(final String authority) {

        return ReactiveSecurityContextHolder.getContext()
            .map(SecurityContext::getAuthentication)
            .map(caller -> AdminDecision.of(caller, authority))
            .defaultIfEmpty(AdminDecision.UNAUTHENTICATED);
    }
}

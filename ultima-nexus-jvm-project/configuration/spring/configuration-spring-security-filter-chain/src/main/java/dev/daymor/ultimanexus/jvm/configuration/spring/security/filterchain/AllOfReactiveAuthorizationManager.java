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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.util.List;

import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.authorization.ReactiveAuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.server.authorization.AuthorizationContext;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Grants an exchange only when every one of its managers grants it — the reactive peer of
 * {@code AuthorizationManagers.allOf}, which Spring Security offers for the servlet stack only.
 *
 * <p>
 * The managers are asked in order and the first refusal is the answer, so a caller is told the first requirement it
 * does not meet. The authentication is resolved once and shared by every manager.
 * </p>
 *
 * {@snippet :
 * spec.pathMatchers(HttpMethod.POST, pattern)
 *     .access(new AllOfReactiveAuthorizationManager(List.of(AuthorityReactiveAuthorizationManager.hasAnyRole("USER"),
 *         AuthorityReactiveAuthorizationManager.hasAnyRole("AUDITOR"))));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class AllOfReactiveAuthorizationManager implements ReactiveAuthorizationManager<AuthorizationContext> {

    /** The managers that must all grant the exchange, in the order they are asked. */
    private final List<ReactiveAuthorizationManager<AuthorizationContext>> managers;

    /**
     * Creates the composite.
     *
     * @param managers the managers that must all grant the exchange; at least one.
     */
    AllOfReactiveAuthorizationManager(final List<ReactiveAuthorizationManager<AuthorizationContext>> managers) {

        if (managers.isEmpty()) {

            throw new IllegalArgumentException("At least one authorization manager is required");
        }
        this.managers = List.copyOf(managers);
    }

    @Override
    public Mono<AuthorizationResult> authorize(
        final Mono<Authentication> authentication, final AuthorizationContext context) {

        final Mono<Authentication> resolved = authentication.cache();
        return Flux.fromIterable(managers)
            .concatMap(manager -> manager.authorize(resolved, context))
            .takeUntil(result -> !result.isGranted())
            .last();
    }
}

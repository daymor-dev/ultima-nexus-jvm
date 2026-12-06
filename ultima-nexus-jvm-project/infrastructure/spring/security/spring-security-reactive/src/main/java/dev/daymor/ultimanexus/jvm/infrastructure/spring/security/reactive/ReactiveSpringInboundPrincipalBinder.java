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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.Flow;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * {@link ReactiveInboundPrincipalBinder} over the Reactor context.
 *
 * <p>
 * The principal's authentication is written to the Reactor context of the work's own subscription, where the
 * reactive accessor and the generated services' scope resolver read the acting principal. It needs no
 * thread-bound state, so it cannot leak to another subscription whatever threads the work hops across.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveInboundPrincipalBinder binder = new ReactiveSpringInboundPrincipalBinder();
 *
 * Flow.Publisher<Tag> acting = binder.bind(new SchedulerPrincipal("housekeeper", Set.of("ADMIN")), work);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class ReactiveSpringInboundPrincipalBinder implements ReactiveInboundPrincipalBinder {

    /** The prefix Spring Security gives a role authority. */
    private static final String ROLE_PREFIX = "ROLE_";

    @Override
    public <T> Flow.Publisher<T> bind(final InboundPrincipal principal, final Flow.Publisher<T> work) {

        Objects.requireNonNull(principal, "principal");
        Objects.requireNonNull(work, "work");
        final List<GrantedAuthority> authorities = principal.roles()
            .stream()
            .sorted()
            .<GrantedAuthority>map(role -> new SimpleGrantedAuthority(ROLE_PREFIX + role))
            .toList();
        final UsernamePasswordAuthenticationToken authentication
            = UsernamePasswordAuthenticationToken.authenticated(principal.name(), null, authorities);
        final Flux<T> acting = Flux.defer(() -> ReactorFlow.<T>toFlux(work))
            .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authentication));

        return ReactorFlow.toFlow(acting);
    }
}

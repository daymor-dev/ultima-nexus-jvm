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

import java.util.Set;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.event.SchedulerPrincipal;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveSpringInboundPrincipalBinder}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveSpringInboundPrincipalBinderTest {

    /** The name of the principal the work acts as. */
    private static final String NAME = "housekeeper";

    /** The principal the work acts as. */
    private static final SchedulerPrincipal HOUSEKEEPER = new SchedulerPrincipal(NAME, Set.of("ADMIN", "OPS"));

    /** The binder under test. */
    private final ReactiveSpringInboundPrincipalBinder binder = new ReactiveSpringInboundPrincipalBinder();

    @Test
    void shouldExposeThePrincipalToTheWorkThroughTheReactorContext() {

        final Flow.Publisher<Authentication> work
            = ReactorFlow.toFlow(ReactiveSecurityContextHolder.getContext().map(SecurityContext::getAuthentication));

        final Authentication acting = Mono.from(ReactorFlow.toFlux(binder.bind(HOUSEKEEPER, work))).block();

        assertThat(acting).isNotNull();
        assertThat(acting.getName()).isEqualTo(NAME);
        assertThat(acting.getAuthorities()).extracting(GrantedAuthority::getAuthority)
            .containsExactlyInAnyOrder("ROLE_ADMIN", "ROLE_OPS");
    }

    @Test
    void shouldNotLeaveThePrincipalOutsideTheBoundWork() {

        final Flow.Publisher<Authentication> work
            = ReactorFlow.toFlow(ReactiveSecurityContextHolder.getContext().map(SecurityContext::getAuthentication));

        Mono.from(ReactorFlow.toFlux(binder.bind(HOUSEKEEPER, work))).block();

        assertThat(Mono.from(ReactorFlow.toFlux(work)).block()).isNull();
    }
}

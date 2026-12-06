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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureReport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ReactiveSubjectDataPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccess;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRecord;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAccessDeniedException;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAuthenticationRequiredException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AuthorizingReactiveSubjectDataPort}.
 *
 * <p>
 * The refusals are asserted to stop the wrapped port from being reached, and to be decided at subscription: a check
 * made while the chain is assembled would not see the principal the Reactor context carries.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AuthorizingReactiveSubjectDataPortTest {

    /** The subject entity type. */
    private static final String CUSTOMER = "Customer";

    /** The subject identifier. */
    private static final String CUSTOMER_ID = "cust-1";

    /** The subject the requests name. */
    private static final SubjectRef SUBJECT = SubjectRef.of(CUSTOMER, CUSTOMER_ID);

    /** A fixed instant the stub results carry. */
    private static final Instant NOW = Instant.parse("2026-08-01T12:00:00Z");

    /** The roles the subject entity admits. */
    private static final Set<String> ADMIN_ONLY = Set.of("ADMIN");

    /** The subjects the delegate was subscribed for. */
    private final List<SubjectRef> reached = new ArrayList<>();

    /** How many times the policy was asked. */
    private int decisions;

    @Test
    void shouldStreamTheExportWhenTheCallerIsAdmitted() {

        final AuthorizingReactiveSubjectDataPort port = portFor(SubjectAccess.ALLOWED);

        StepVerifier.create(ReactorFlow.toFlux(port.export(SUBJECT)))
            .expectNext(SubjectRecord.of(CUSTOMER, CUSTOMER_ID, Map.of()))
            .verifyComplete();
        assertThat(reached).containsExactly(SUBJECT);
    }

    @Test
    void shouldAnswerTheErasureWhenTheCallerIsAdmitted() {

        final AuthorizingReactiveSubjectDataPort port = portFor(SubjectAccess.ALLOWED);

        StepVerifier.create(ReactorFlow.toFlux(port.erase(SUBJECT, ErasureStrategy.ANONYMIZE)))
            .expectNextCount(1)
            .verifyComplete();
        assertThat(reached).containsExactly(SUBJECT);
    }

    @Test
    void shouldRefuseTheExportWithoutReadingWhenTheCallerIsNotAdmitted() {

        final AuthorizingReactiveSubjectDataPort port = portFor(SubjectAccess.FORBIDDEN);

        StepVerifier.create(ReactorFlow.toFlux(port.export(SUBJECT)))
            .expectError(SubjectAccessDeniedException.class)
            .verify();
        assertThat(reached).isEmpty();
    }

    @Test
    void shouldRefuseTheErasureWithoutErasingWhenTheCallerIsNotAdmitted() {

        final AuthorizingReactiveSubjectDataPort port = portFor(SubjectAccess.FORBIDDEN);

        StepVerifier.create(ReactorFlow.toFlux(port.erase(SUBJECT, ErasureStrategy.ANONYMIZE)))
            .expectError(SubjectAccessDeniedException.class)
            .verify();
        assertThat(reached).isEmpty();
    }

    @Test
    void shouldAskForSignInWhenNobodyIsSignedIn() {

        final AuthorizingReactiveSubjectDataPort port = portFor(SubjectAccess.UNAUTHENTICATED);

        StepVerifier.create(ReactorFlow.toFlux(port.erase(SUBJECT, ErasureStrategy.ANONYMIZE)))
            .expectError(SubjectAuthenticationRequiredException.class)
            .verify();
        assertThat(reached).isEmpty();
    }

    @Test
    void shouldDecideAtSubscriptionRatherThanWhileAssembling() {

        final AuthorizingReactiveSubjectDataPort port = portFor(SubjectAccess.ALLOWED);

        final Flow.Publisher<SubjectRecord> export = port.export(SUBJECT);

        assertThat(decisions).isZero();
        StepVerifier.create(ReactorFlow.toFlux(export)).expectNextCount(1).verifyComplete();
        assertThat(decisions).isEqualTo(1);
    }

    private AuthorizingReactiveSubjectDataPort portFor(final SubjectAccess decision) {

        final ReactiveSubjectDataPort delegate = new ReactiveSubjectDataPort() {

            @Override
            public Flow.Publisher<SubjectRecord> export(final SubjectRef subject) {

                reached.add(subject);
                return ReactorFlow.toFlow(Flux.just(SubjectRecord.of(CUSTOMER, CUSTOMER_ID, Map.of())));
            }

            @Override
            public Flow.Publisher<ErasureReport> erase(final SubjectRef subject, final ErasureStrategy strategy) {

                reached.add(subject);
                return ReactorFlow.toFlow(Flux.just(ErasureReport.complete(subject, NOW, null, List.of())));
            }
        };
        return new AuthorizingReactiveSubjectDataPort(delegate, (subject, roles) -> {

            decisions++;
            return decision;
        }, type -> ADMIN_ONLY);
    }
}

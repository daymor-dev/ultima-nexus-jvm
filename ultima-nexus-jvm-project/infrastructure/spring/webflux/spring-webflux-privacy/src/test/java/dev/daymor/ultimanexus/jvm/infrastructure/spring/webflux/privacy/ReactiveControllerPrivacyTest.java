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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.privacy;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureReport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureRequest;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.LegalHold;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ReactiveSubjectDataPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccess;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccessPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRecord;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.application.exception.ErasureWithheldException;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAccessDeniedException;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAuthenticationRequiredException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveControllerPrivacy}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveControllerPrivacyTest {

    /** The subject entity type the controller answers for. */
    private static final String CUSTOMER = "Customer";

    /** The subject identifier requests carry. */
    private static final String CUSTOMER_ID = "cust-1";

    /** The entity a retention obligation covers. */
    private static final String INVOICE = "Invoice";

    /** The stated lawful retention reason. */
    private static final String TAX_RETENTION = "tax-retention";

    /** A fixed instant the reports carry. */
    private static final Instant NOW = Instant.parse("2026-08-01T12:00:00Z");

    /** The principal recorded on an erasure. */
    private static final String PRIVACY_OFFICER = "privacy-officer";

    /** The roles the stub controller admits besides the subject. */
    private static final Set<String> ADMIN_ROLES = Set.of("ADMIN");

    /** A policy admitting everyone, for the tests that are not about access. */
    private static final SubjectAccessPolicy ALLOW_ALL = (subject, roles) -> SubjectAccess.ALLOWED;

    /** The subject the requests are about. */
    private static final SubjectRef SUBJECT = SubjectRef.of(CUSTOMER, CUSTOMER_ID);

    @Test
    void shouldStreamEveryRecordWhenExporting() {

        final ReactiveControllerPrivacy controller
            = controller(Flux.just(SubjectRecord.of(CUSTOMER, CUSTOMER_ID, Map.of("email", "alice@example.com")),
                SubjectRecord.of("Order", "ord-1", Map.of("deliveryAddress", "12 Rue de la Paix"))), Mono.empty());

        StepVerifier.create(controller.exportSubject(CUSTOMER_ID)).expectNextCount(2).verifyComplete();
    }

    @Test
    void shouldCompleteWithoutEmittingWhenNothingIsHeldAboutTheSubject() {

        final ReactiveControllerPrivacy controller = controller(Flux.empty(), Mono.empty());

        StepVerifier.create(controller.exportSubject(CUSTOMER_ID)).verifyComplete();
    }

    @Test
    void shouldEmitTheReportWhenTheErasureWasComplete() {

        final ErasureReport complete = ErasureReport.complete(SUBJECT, NOW, PRIVACY_OFFICER, List.of());
        final ReactiveControllerPrivacy controller = controller(Flux.empty(), Mono.just(complete));

        StepVerifier.create(controller.eraseSubject(CUSTOMER_ID, new ErasureRequest(null)))
            .expectNext(complete)
            .verifyComplete();
    }

    @Test
    void shouldFailTheChainWhenRetentionObligationCoveredPartOfIt() {

        final ErasureReport partial = ErasureReport.partial(SUBJECT, NOW, PRIVACY_OFFICER, List.of(),
            List.of(LegalHold.openEnded(INVOICE, TAX_RETENTION)));
        final ReactiveControllerPrivacy controller = controller(Flux.empty(), Mono.just(partial));

        // The gate must fire on the reactive path too: a check placed around the erase call would inspect a
        // publisher that has not run, and would report every erasure as complete.
        StepVerifier.create(controller.eraseSubject(CUSTOMER_ID, new ErasureRequest(null)))
            .expectErrorSatisfies(thrown -> assertThat(thrown).isInstanceOf(ErasureWithheldException.class)
                .extracting(error -> ((ErasureWithheldException) error).getWithheldReasons())
                .isEqualTo(List.of(INVOICE + ": " + TAX_RETENTION)))
            .verify();
    }

    @Test
    void shouldNotTouchThePortUntilTheResultIsSubscribed() {

        final RecordingPort port = new RecordingPort(Flux.empty(), Mono.empty());
        final ReactiveControllerPrivacy controller = controllerOver(port);

        controller.eraseSubject(CUSTOMER_ID, new ErasureRequest(null));

        // The port is called at assembly, but nothing it returns has run — the report is only inspected on
        // subscription, which is what makes the withheld gate correct.
        assertThat(port.erasureSubscribed()).isFalse();
    }

    @Test
    void shouldDefaultToAnonymizingWhenTheRequestNamesNoStrategy() {

        final RecordingPort port
            = new RecordingPort(Flux.empty(), Mono.just(ErasureReport.complete(SUBJECT, NOW, null, List.of())));

        StepVerifier.create(controllerOver(port).eraseSubject(CUSTOMER_ID, new ErasureRequest(null)))
            .expectNextCount(1)
            .verifyComplete();

        assertThat(port.requestedStrategy()).isEqualTo(ErasureStrategy.ANONYMIZE);
    }

    @Test
    void shouldPassTheRequestedStrategyThrough() {

        final RecordingPort port
            = new RecordingPort(Flux.empty(), Mono.just(ErasureReport.complete(SUBJECT, NOW, null, List.of())));

        StepVerifier
            .create(controllerOver(port).eraseSubject(CUSTOMER_ID, new ErasureRequest(ErasureStrategy.CRYPTO_SHRED)))
            .expectNextCount(1)
            .verifyComplete();

        assertThat(port.requestedStrategy()).isEqualTo(ErasureStrategy.CRYPTO_SHRED);
    }

    @Test
    void shouldAnswerUnauthorizedAndNeverReadWhenNobodyIsSignedInToAnExport() {

        final RecordingPort port
            = new RecordingPort(Flux.just(SubjectRecord.of(CUSTOMER, CUSTOMER_ID, Map.of())), Mono.empty());
        final ReactiveControllerPrivacy anonymous
            = new StubPrivacyController(port, (subject, roles) -> SubjectAccess.UNAUTHENTICATED);

        StepVerifier.create(anonymous.exportSubject(CUSTOMER_ID))
            .expectError(SubjectAuthenticationRequiredException.class)
            .verify();
        assertThat(port.wasTouched()).isFalse();
    }

    @Test
    void shouldAnswerForbiddenAndNeverReadWhenTheCallerIsNotAdmittedToAnExport() {

        final RecordingPort port
            = new RecordingPort(Flux.just(SubjectRecord.of(CUSTOMER, CUSTOMER_ID, Map.of())), Mono.empty());
        final ReactiveControllerPrivacy stranger
            = new StubPrivacyController(port, (subject, roles) -> SubjectAccess.FORBIDDEN);

        StepVerifier.create(stranger.exportSubject(CUSTOMER_ID))
            .expectError(SubjectAccessDeniedException.class)
            .verify();
        assertThat(port.wasTouched()).isFalse();
    }

    @Test
    void shouldAnswerUnauthorizedAndNeverEraseWhenNobodyIsSignedInToAnErasure() {

        final RecordingPort port
            = new RecordingPort(Flux.empty(), Mono.just(ErasureReport.complete(SUBJECT, NOW, null, List.of())));
        final ReactiveControllerPrivacy anonymous
            = new StubPrivacyController(port, (subject, roles) -> SubjectAccess.UNAUTHENTICATED);

        StepVerifier.create(anonymous.eraseSubject(CUSTOMER_ID, new ErasureRequest(null)))
            .expectError(SubjectAuthenticationRequiredException.class)
            .verify();
        assertThat(port.wasTouched()).isFalse();
    }

    @Test
    void shouldAnswerForbiddenAndNeverEraseWhenTheCallerIsNotAdmittedToAnErasure() {

        final RecordingPort port
            = new RecordingPort(Flux.empty(), Mono.just(ErasureReport.complete(SUBJECT, NOW, null, List.of())));
        final ReactiveControllerPrivacy stranger
            = new StubPrivacyController(port, (subject, roles) -> SubjectAccess.FORBIDDEN);

        StepVerifier.create(stranger.eraseSubject(CUSTOMER_ID, new ErasureRequest(null)))
            .expectError(SubjectAccessDeniedException.class)
            .verify();
        assertThat(port.wasTouched()).isFalse();
    }

    @Test
    void shouldNotDecideUntilSubscribedSoThePrincipalInTheReactorContextIsTheOneAsked() {

        final int[] decisions = {
            0
        };
        final RecordingPort port = new RecordingPort(Flux.empty(), Mono.empty());
        final ReactiveControllerPrivacy controller = new StubPrivacyController(port, (subject, roles) -> {

            decisions[0]++;
            return SubjectAccess.ALLOWED;
        });

        final Flux<SubjectRecord> assembled = controller.exportSubject(CUSTOMER_ID);

        assertThat(decisions[0]).isZero();
        StepVerifier.create(assembled).verifyComplete();
        assertThat(decisions[0]).isEqualTo(1);
    }

    @Test
    void shouldAskThePolicyAboutTheAdmittedRoles() {

        final AtomicReference<Set<String>> askedRoles = new AtomicReference<>();
        final ReactiveControllerPrivacy controller
            = new StubPrivacyController(new RecordingPort(Flux.empty(), Mono.empty()), (subject, roles) -> {

                askedRoles.set(roles);
                return SubjectAccess.ALLOWED;
            });

        StepVerifier.create(controller.exportSubject(CUSTOMER_ID)).verifyComplete();

        assertThat(askedRoles.get()).containsExactlyInAnyOrderElementsOf(ADMIN_ROLES);
    }

    private static
        ReactiveControllerPrivacy controller(final Flux<SubjectRecord> records, final Mono<ErasureReport> report) {

        return controllerOver(new RecordingPort(records, report));
    }

    private static ReactiveControllerPrivacy controllerOver(final ReactiveSubjectDataPort port) {

        return new StubPrivacyController(port, ALLOW_ALL);
    }

    /**
     * The generated reactive controller's stand-in.
     *
     * @param  port   the reactive port the controller delegates to.
     * @param  policy the access policy the controller consults.
     * @author        Malcolm Rozé
     * @since         0.9.0
     */
    private record StubPrivacyController(ReactiveSubjectDataPort port, SubjectAccessPolicy policy)
        implements ReactiveControllerPrivacy {

        @Override
        public SubjectAccessPolicy getSubjectAccessPolicy() {

            return policy;
        }

        @Override
        public Set<String> getAccessRoles() {

            return ADMIN_ROLES;
        }

        @Override
        public ReactiveSubjectDataPort getReactiveSubjectDataPort() {

            return port;
        }

        @Override
        public String getSubjectType() {

            return CUSTOMER;
        }
    }

    /**
     * A reactive port recording what it was asked for.
     *
     * <p>
     * Hand-written rather than mocked because the tests assert on whether
     * the returned publishers were <em>subscribed</em>, which a stubbed
     * return value cannot express.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class RecordingPort implements ReactiveSubjectDataPort {

        /** The records an export publishes. */
        private final Flux<SubjectRecord> records;

        /** The report an erasure publishes. */
        private final Mono<ErasureReport> report;

        /** The strategy the last erasure asked for. */
        private ErasureStrategy requested = ErasureStrategy.HARD_DELETE;

        /** Whether the erasure publisher was subscribed. */
        private boolean subscribed;

        /** Whether the port was asked for anything at all. */
        private boolean touched;

        RecordingPort(final Flux<SubjectRecord> records, final Mono<ErasureReport> report) {

            this.records = records;
            this.report = report;
        }

        ErasureStrategy requestedStrategy() {

            return requested;
        }

        boolean wasTouched() {

            return touched;
        }

        boolean erasureSubscribed() {

            return subscribed;
        }

        @Override
        public Flow.Publisher<SubjectRecord> export(final SubjectRef subject) {

            touched = true;
            return JdkFlowAdapter.publisherToFlowPublisher(records);
        }

        @Override
        public Flow.Publisher<ErasureReport> erase(final SubjectRef subject, final ErasureStrategy strategy) {

            touched = true;
            requested = strategy;
            return JdkFlowAdapter.publisherToFlowPublisher(report.doOnSubscribe(subscription -> subscribed = true));
        }
    }
}

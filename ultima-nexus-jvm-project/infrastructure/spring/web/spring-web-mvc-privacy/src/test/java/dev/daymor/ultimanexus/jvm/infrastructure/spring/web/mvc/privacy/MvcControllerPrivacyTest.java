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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.privacy;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasedEntity;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureReport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureRequest;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.LegalHold;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccess;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccessPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectDataPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectExport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.application.exception.ErasureWithheldException;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAccessDeniedException;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAuthenticationRequiredException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link MvcControllerPrivacy}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MvcControllerPrivacyTest {

    /** The subject entity type the controller answers for. */
    private static final String CUSTOMER = "Customer";

    /** The subject identifier requests carry. */
    private static final String CUSTOMER_ID = "cust-1";

    /** The tenant a tenant-scoped controller reports. */
    private static final String TENANT = "acme";

    /** The entity a retention obligation covers. */
    private static final String INVOICE = "Invoice";

    /** The stated lawful retention reason. */
    private static final String TAX_RETENTION = "tax-retention";

    /** A fixed instant the reports carry. */
    private static final Instant NOW = Instant.parse("2026-08-01T12:00:00Z");

    /** The identifier of a subject the application holds nothing about. */
    private static final String UNKNOWN_ID = "unknown";

    /** The principal recorded on an erasure. */
    private static final String PRIVACY_OFFICER = "privacy-officer";

    /** Rows a complete erasure reports. */
    private static final long ERASED_ROWS = 2L;

    /** The roles the stub controller admits besides the subject. */
    private static final Set<String> ADMIN_ROLES = Set.of("ADMIN");

    /** A policy admitting everyone, for the tests that are not about access. */
    private static final SubjectAccessPolicy ALLOW_ALL = (subject, roles) -> SubjectAccess.ALLOWED;

    /** The port the controller delegates to. */
    private final SubjectDataPort port = mock(SubjectDataPort.class);

    @Test
    void shouldReturnTheSubjectsDataWhenExporting() {

        final SubjectExport export = SubjectExport.empty(SubjectRef.of(CUSTOMER, CUSTOMER_ID), NOW);
        given(port.export(any())).willReturn(export);

        final ResponseEntity<SubjectExport> response = controller().exportSubject(CUSTOMER_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(export);
    }

    @Test
    void shouldAnswerAnEmptyExportRatherThanNotFoundForAnUnknownSubject() {

        given(port.export(any())).willReturn(SubjectExport.empty(SubjectRef.of(CUSTOMER, UNKNOWN_ID), NOW));

        final ResponseEntity<SubjectExport> response = controller().exportSubject(UNKNOWN_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull().extracting(SubjectExport::isEmpty).isEqualTo(true);
    }

    @Test
    void shouldReturnTheReportWhenTheErasureWasComplete() {

        given(port.erase(any(), any())).willReturn(ErasureReport.complete(SubjectRef.of(CUSTOMER, CUSTOMER_ID), NOW,
            PRIVACY_OFFICER, List.of(ErasedEntity.of(CUSTOMER, ERASED_ROWS, ErasureStrategy.ANONYMIZE))));

        final ResponseEntity<ErasureReport> response = controller().eraseSubject(CUSTOMER_ID, new ErasureRequest(null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull().extracting(ErasureReport::totalRowsErased).isEqualTo(ERASED_ROWS);
    }

    @Test
    void shouldRaiseWithheldWhenRetentionObligationCoveredPartOfIt() {

        given(port.erase(any(), any())).willReturn(ErasureReport.partial(SubjectRef.of(CUSTOMER, CUSTOMER_ID), NOW,
            PRIVACY_OFFICER, List.of(), List.of(LegalHold.openEnded(INVOICE, TAX_RETENTION))));

        assertThatThrownBy(() -> controller().eraseSubject(CUSTOMER_ID, new ErasureRequest(null)))
            .isInstanceOf(ErasureWithheldException.class)
            .extracting(thrown -> ((ErasureWithheldException) thrown).getWithheldReasons())
            .asInstanceOf(InstanceOfAssertFactories.list(String.class))
            .containsExactly(INVOICE + ": " + TAX_RETENTION);
    }

    @Test
    void shouldReportTheLapseInstantWhenTheHoldIsBounded() {

        final Instant until = Instant.parse("2033-01-01T00:00:00Z");
        given(port.erase(any(), any())).willReturn(ErasureReport.partial(SubjectRef.of(CUSTOMER, CUSTOMER_ID), NOW,
            null, List.of(), List.of(LegalHold.until(INVOICE, TAX_RETENTION, until))));

        assertThatThrownBy(() -> controller().eraseSubject(CUSTOMER_ID, new ErasureRequest(null)))
            .isInstanceOf(ErasureWithheldException.class)
            .hasMessageContaining("retention obligation");
    }

    @Test
    void shouldDefaultToAnonymizingWhenTheRequestNamesNoStrategy() {

        given(port.erase(any(), any()))
            .willReturn(ErasureReport.complete(SubjectRef.of(CUSTOMER, CUSTOMER_ID), NOW, null, List.of()));

        controller().eraseSubject(CUSTOMER_ID, new ErasureRequest(null));

        final ArgumentCaptor<ErasureStrategy> strategy = ArgumentCaptor.forClass(ErasureStrategy.class);
        then(port).should().erase(any(), strategy.capture());
        assertThat(strategy.getValue()).isEqualTo(ErasureStrategy.ANONYMIZE);
    }

    @Test
    void shouldPassTheRequestedStrategyThrough() {

        given(port.erase(any(), any()))
            .willReturn(ErasureReport.complete(SubjectRef.of(CUSTOMER, CUSTOMER_ID), NOW, null, List.of()));

        controller().eraseSubject(CUSTOMER_ID, new ErasureRequest(ErasureStrategy.CRYPTO_SHRED));

        final ArgumentCaptor<ErasureStrategy> strategy = ArgumentCaptor.forClass(ErasureStrategy.class);
        then(port).should().erase(any(), strategy.capture());
        assertThat(strategy.getValue()).isEqualTo(ErasureStrategy.CRYPTO_SHRED);
    }

    @Test
    void shouldScopeTheSubjectToTheTenantWhenTheControllerReportsOne() {

        given(port.export(any())).willReturn(SubjectExport.empty(SubjectRef.of(CUSTOMER, CUSTOMER_ID, TENANT), NOW));

        tenantScopedController().exportSubject(CUSTOMER_ID);

        final ArgumentCaptor<SubjectRef> subject = ArgumentCaptor.forClass(SubjectRef.class);
        then(port).should().export(subject.capture());
        assertThat(subject.getValue().tenant()).isEqualTo(TENANT);
    }

    @Test
    void shouldLeaveTheSubjectUnscopedInSingleTenantDeployment() {

        given(port.export(any())).willReturn(SubjectExport.empty(SubjectRef.of(CUSTOMER, CUSTOMER_ID), NOW));

        controller().exportSubject(CUSTOMER_ID);

        final ArgumentCaptor<SubjectRef> subject = ArgumentCaptor.forClass(SubjectRef.class);
        then(port).should().export(subject.capture());
        assertThat(subject.getValue().tenant()).isNull();
    }

    @Test
    void shouldAnswerUnauthorizedAndNeverReadWhenNobodyIsSignedInToAnExport() {

        final MvcControllerPrivacy anonymous = withPolicy((subject, roles) -> SubjectAccess.UNAUTHENTICATED);

        assertThatThrownBy(() -> anonymous.exportSubject(CUSTOMER_ID))
            .isInstanceOf(SubjectAuthenticationRequiredException.class);
        then(port).shouldHaveNoInteractions();
    }

    @Test
    void shouldAnswerForbiddenAndNeverReadWhenTheCallerIsNotAdmittedToAnExport() {

        final MvcControllerPrivacy stranger = withPolicy((subject, roles) -> SubjectAccess.FORBIDDEN);

        assertThatThrownBy(() -> stranger.exportSubject(CUSTOMER_ID)).isInstanceOf(SubjectAccessDeniedException.class);
        then(port).shouldHaveNoInteractions();
    }

    @Test
    void shouldAnswerUnauthorizedAndNeverEraseWhenNobodyIsSignedInToAnErasure() {

        final MvcControllerPrivacy anonymous = withPolicy((subject, roles) -> SubjectAccess.UNAUTHENTICATED);

        assertThatThrownBy(() -> anonymous.eraseSubject(CUSTOMER_ID, new ErasureRequest(null)))
            .isInstanceOf(SubjectAuthenticationRequiredException.class);
        then(port).shouldHaveNoInteractions();
    }

    @Test
    void shouldAnswerForbiddenAndNeverEraseWhenTheCallerIsNotAdmittedToAnErasure() {

        final MvcControllerPrivacy stranger = withPolicy((subject, roles) -> SubjectAccess.FORBIDDEN);

        assertThatThrownBy(() -> stranger.eraseSubject(CUSTOMER_ID, new ErasureRequest(null)))
            .isInstanceOf(SubjectAccessDeniedException.class);
        then(port).shouldHaveNoInteractions();
    }

    @Test
    void shouldAskThePolicyAboutTheNamedSubjectAndTheAdmittedRoles() {

        given(port.export(any())).willReturn(SubjectExport.empty(SubjectRef.of(CUSTOMER, CUSTOMER_ID, TENANT), NOW));
        final SubjectRef[] asked = new SubjectRef[1];
        final AtomicReference<Set<String>> askedRoles = new AtomicReference<>();
        final SubjectAccessPolicy recording = (subject, roles) -> {

            asked[0] = subject;
            askedRoles.set(roles);
            return SubjectAccess.ALLOWED;
        };

        new StubPrivacyController(port, TENANT, recording).exportSubject(CUSTOMER_ID);

        assertThat(asked[0]).isEqualTo(SubjectRef.of(CUSTOMER, CUSTOMER_ID, TENANT));
        assertThat(askedRoles.get()).containsExactlyInAnyOrderElementsOf(ADMIN_ROLES);
    }

    private MvcControllerPrivacy controller() {

        return new StubPrivacyController(port, "", ALLOW_ALL);
    }

    private MvcControllerPrivacy withPolicy(final SubjectAccessPolicy policy) {

        return new StubPrivacyController(port, "", policy);
    }

    private MvcControllerPrivacy tenantScopedController() {

        return new StubPrivacyController(port, TENANT, ALLOW_ALL);
    }

    /**
     * The generated controller's stand-in, supplying the port and the
     * subject type the base interface asks for.
     *
     * @param  port   the subject-data port the controller delegates to.
     * @param  tenant the tenant the controller reports, empty when the
     *                deployment is single-tenant.
     * @param  policy the access policy the controller consults.
     * @author        Malcolm Rozé
     * @since         0.9.0
     */
    private record StubPrivacyController(SubjectDataPort port, String tenant, SubjectAccessPolicy policy)
        implements MvcControllerPrivacy {

        @Override
        public SubjectAccessPolicy getSubjectAccessPolicy() {

            return policy;
        }

        @Override
        public Set<String> getAccessRoles() {

            return ADMIN_ROLES;
        }

        @Override
        public SubjectDataPort getSubjectDataPort() {

            return port;
        }

        @Override
        public String getSubjectType() {

            return CUSTOMER;
        }

        @Override
        public String getTenant() {

            return tenant;
        }
    }
}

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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasedEntity;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureReport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.LegalHold;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.LegalHoldPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectExport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectKeyStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRecord;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectTrailErasurePort;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link SubjectErasureOrchestrator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SubjectErasureOrchestratorTest {

    /** The subject entity type. */
    private static final String CUSTOMER = "Customer";

    /** A directly-referencing entity type. */
    private static final String ORDER = "Order";

    /** An entity type held under a retention obligation. */
    private static final String INVOICE = "Invoice";

    /** The stated lawful retention reason. */
    private static final String TAX_RETENTION = "tax-retention";

    /** The subject the requests are about. */
    private static final SubjectRef SUBJECT = SubjectRef.of(CUSTOMER, "cust-1");

    /** A fixed clock so the recorded instants are deterministic. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-08-01T12:00:00Z"), ZoneOffset.UTC);

    /** Rows the customer contribution reports. */
    private static final long CUSTOMER_ROWS = 1L;

    /** Rows the order contribution reports. */
    private static final long ORDER_ROWS = 3L;

    /** A transitively-referencing entity type. */
    private static final String SHIPMENT = "Shipment";

    /** The principal recorded on an erasure. */
    private static final String PRIVACY_OFFICER = "privacy-officer";

    @Test
    void shouldEraseEveryEntityWhenNoHoldApplies() {

        final RecordingContribution customer = new RecordingContribution(CUSTOMER, 0, CUSTOMER_ROWS);
        final RecordingContribution order = new RecordingContribution(ORDER, 1, ORDER_ROWS);

        final ErasureReport report = orchestrator(List.of(customer, order)).erase(SUBJECT, ErasureStrategy.ANONYMIZE);

        assertThat(report.isPartial()).isFalse();
        assertThat(report.erased()).extracting(ErasedEntity::entityType).containsExactly(ORDER, CUSTOMER);
        assertThat(report.totalRowsErased()).isEqualTo(CUSTOMER_ROWS + ORDER_ROWS);
    }

    @Test
    void shouldEraseFurthestEntityFirstSoConstraintsHold() {

        final RecordingContribution customer = new RecordingContribution(CUSTOMER, 0, CUSTOMER_ROWS);
        final RecordingContribution order = new RecordingContribution(ORDER, 1, ORDER_ROWS);
        final RecordingContribution shipment = new RecordingContribution(SHIPMENT, 2, CUSTOMER_ROWS);
        final List<String> erasedOrder = new ArrayList<>();
        customer.onErase(erasedOrder::add);
        order.onErase(erasedOrder::add);
        shipment.onErase(erasedOrder::add);

        orchestrator(List.of(customer, order, shipment)).erase(SUBJECT, ErasureStrategy.ANONYMIZE);

        assertThat(erasedOrder).containsExactly(SHIPMENT, ORDER, CUSTOMER);
    }

    @Test
    void shouldWithholdHeldEntityAndReportTheReason() {

        final RecordingContribution customer = new RecordingContribution(CUSTOMER, 0, CUSTOMER_ROWS);
        final RecordingContribution invoice = new RecordingContribution(INVOICE, 1, ORDER_ROWS);
        final LegalHoldPort holds = subject -> List.of(LegalHold.openEnded(INVOICE, TAX_RETENTION));

        final ErasureReport report
            = orchestrator(List.of(customer, invoice), holds).erase(SUBJECT, ErasureStrategy.ANONYMIZE);

        assertThat(report.isPartial()).isTrue();
        assertThat(report.erased()).extracting(ErasedEntity::entityType).containsExactly(CUSTOMER);
        assertThat(report.withheld()).singleElement()
            .satisfies(hold -> assertThat(hold.reason()).isEqualTo(TAX_RETENTION));
        assertThat(invoice.erasedCalls()).isZero();
    }

    @Test
    void shouldIgnoreHoldThatHasAlreadyLapsed() {

        final RecordingContribution invoice = new RecordingContribution(INVOICE, 0, ORDER_ROWS);
        final LegalHoldPort holds
            = subject -> List.of(LegalHold.until(INVOICE, TAX_RETENTION, Instant.parse("2020-01-01T00:00:00Z")));

        final ErasureReport report = orchestrator(List.of(invoice), holds).erase(SUBJECT, ErasureStrategy.ANONYMIZE);

        assertThat(report.isPartial()).isFalse();
        assertThat(invoice.erasedCalls()).isEqualTo(1);
    }

    @Test
    void shouldDestroyTheSubjectKeyWhenCryptoShredding() {

        final SubjectKeyStorePort keyStore = mock(SubjectKeyStorePort.class);
        given(keyStore.destroy(SUBJECT)).willReturn(true);

        orchestrator(List.of(new RecordingContribution(CUSTOMER, 0, CUSTOMER_ROWS)), null, keyStore, null)
            .erase(SUBJECT, ErasureStrategy.CRYPTO_SHRED);

        then(keyStore).should().destroy(SUBJECT);
    }

    @Test
    void shouldNotDestroyTheKeyForStrategyThatDoesNotShred() {

        final SubjectKeyStorePort keyStore = mock(SubjectKeyStorePort.class);

        orchestrator(List.of(new RecordingContribution(CUSTOMER, 0, CUSTOMER_ROWS)), null, keyStore, null)
            .erase(SUBJECT, ErasureStrategy.HARD_DELETE);

        then(keyStore).should(never()).destroy(SUBJECT);
    }

    @Test
    void shouldEraseTheAuditTrailWhenNothingIsHeld() {

        final SubjectTrailErasurePort trail = mock(SubjectTrailErasurePort.class);

        orchestrator(List.of(new RecordingContribution(CUSTOMER, 0, CUSTOMER_ROWS)), null, null, trail).erase(SUBJECT,
            ErasureStrategy.ANONYMIZE);

        then(trail).should().eraseTrail(SUBJECT);
    }

    @Test
    void shouldKeepTheAuditTrailWhenSomethingIsHeld() {

        final SubjectTrailErasurePort trail = mock(SubjectTrailErasurePort.class);
        final LegalHoldPort holds = subject -> List.of(LegalHold.openEnded(INVOICE, TAX_RETENTION));

        orchestrator(List.of(new RecordingContribution(INVOICE, 0, ORDER_ROWS)), holds, null, trail).erase(SUBJECT,
            ErasureStrategy.ANONYMIZE);

        then(trail).should(never()).eraseTrail(SUBJECT);
    }

    @Test
    void shouldRecordTheRequestingPrincipal() {

        final SecurityContextAccessor accessor = mock(SecurityContextAccessor.class);
        given(accessor.currentPrincipal())
            .willReturn(Optional.of(new Principal("id-1", PRIVACY_OFFICER, Set.of(), Map.of())));

        final ErasureReport report = orchestratorWithSecurity(accessor).erase(SUBJECT, ErasureStrategy.ANONYMIZE);

        assertThat(report.erasedBy()).isEqualTo(PRIVACY_OFFICER);
    }

    @Test
    void shouldOmitEntityThatHeldNoRowsForTheSubject() {

        final RecordingContribution customer = new RecordingContribution(CUSTOMER, 0, CUSTOMER_ROWS);
        final RecordingContribution empty = new RecordingContribution(ORDER, 1, 0L);

        final ErasureReport report = orchestrator(List.of(customer, empty)).erase(SUBJECT, ErasureStrategy.ANONYMIZE);

        assertThat(report.erased()).extracting(ErasedEntity::entityType).containsExactly(CUSTOMER);
    }

    @Test
    void shouldReadEveryEntityNearestTheSubjectFirstWhenExporting() {

        final RecordingContribution customer = new RecordingContribution(CUSTOMER, 0, CUSTOMER_ROWS);
        final RecordingContribution order = new RecordingContribution(ORDER, 1, ORDER_ROWS);

        final SubjectExport export = orchestrator(List.of(customer, order)).export(SUBJECT);

        assertThat(export.records()).extracting(SubjectRecord::entityType).containsExactly(CUSTOMER, ORDER);
        assertThat(export.generatedAt()).isEqualTo(CLOCK.instant());
    }

    private static SubjectErasureOrchestrator orchestrator(final List<SubjectDataContribution> contributions) {

        return orchestrator(contributions, null, null, null);
    }

    private static SubjectErasureOrchestrator orchestrator(
        final List<SubjectDataContribution> contributions, final LegalHoldPort holds) {

        return orchestrator(contributions, holds, null, null);
    }

    private static SubjectErasureOrchestrator orchestrator(
        final List<SubjectDataContribution> contributions, final @Nullable LegalHoldPort holds,
        final @Nullable SubjectKeyStorePort keyStore, final @Nullable SubjectTrailErasurePort trail) {

        return new SubjectErasureOrchestrator(contributions, new PrivacySupportPorts(provider(holds),
            provider(keyStore), provider(trail), provider(null), provider(null)), CLOCK);
    }

    private static SubjectErasureOrchestrator orchestratorWithSecurity(final SecurityContextAccessor accessor) {

        return new SubjectErasureOrchestrator(List.of(new RecordingContribution(CUSTOMER, 0, CUSTOMER_ROWS)),
            new PrivacySupportPorts(provider(null), provider(null), provider(null), provider(accessor), provider(null)),
            CLOCK);
    }

    @SuppressWarnings("unchecked")
    private static <T> ObjectProvider<T> provider(final @Nullable T value) {

        final ObjectProvider<T> objectProvider = mock(ObjectProvider.class);
        given(objectProvider.getIfAvailable()).willReturn(value);
        return objectProvider;
    }
}

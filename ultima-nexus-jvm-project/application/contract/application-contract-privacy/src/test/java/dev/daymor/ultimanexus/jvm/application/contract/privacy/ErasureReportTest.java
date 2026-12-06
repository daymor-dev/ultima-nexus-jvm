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

package dev.daymor.ultimanexus.jvm.application.contract.privacy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ErasureReport}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ErasureReportTest {

    /** The subject entity type. */
    private static final String CUSTOMER = "Customer";

    /** The related entity type. */
    private static final String ORDER = "Order";

    /** The held entity type. */
    private static final String INVOICE = "Invoice";

    /** The stated lawful retention reason. */
    private static final String TAX_RETENTION = "tax-retention";

    /** The subject the reports are about. */
    private static final SubjectRef SUBJECT = SubjectRef.of(CUSTOMER, "cust-1");

    /** A fixed erasure instant. */
    private static final Instant ERASED_AT = Instant.parse("2026-08-01T12:00:00Z");

    /** The principal that requested the erasure. */
    private static final String ERASED_BY = "privacy-officer";

    /** Rows erased from the subject entity. */
    private static final long CUSTOMER_ROWS = 1L;

    /** Rows erased from the related entity. */
    private static final long ORDER_ROWS = 3L;

    @Test
    void shouldNotBePartialWhenNothingWasWithheld() {

        final ErasureReport report = ErasureReport.complete(SUBJECT, ERASED_AT, ERASED_BY,
            List.of(ErasedEntity.of(CUSTOMER, CUSTOMER_ROWS, ErasureStrategy.ANONYMIZE)));

        assertThat(report.isPartial()).isFalse();
        assertThat(report.withheld()).isEmpty();
    }

    @Test
    void shouldBePartialWhenLegalHoldWithheldData() {

        final ErasureReport report = ErasureReport.partial(SUBJECT, ERASED_AT, ERASED_BY,
            List.of(ErasedEntity.of(CUSTOMER, CUSTOMER_ROWS, ErasureStrategy.ANONYMIZE)),
            List.of(LegalHold.openEnded(INVOICE, TAX_RETENTION)));

        assertThat(report.isPartial()).isTrue();
        assertThat(report.withheld()).singleElement()
            .satisfies(hold -> assertThat(hold.reason()).isEqualTo(TAX_RETENTION));
    }

    @Test
    void shouldSumRowsAcrossEveryErasedEntity() {

        final ErasureReport report = ErasureReport.complete(SUBJECT, ERASED_AT, ERASED_BY,
            List.of(ErasedEntity.of(CUSTOMER, CUSTOMER_ROWS, ErasureStrategy.ANONYMIZE),
                ErasedEntity.of(ORDER, ORDER_ROWS, ErasureStrategy.ANONYMIZE)));

        assertThat(report.totalRowsErased()).isEqualTo(CUSTOMER_ROWS + ORDER_ROWS);
    }

    @Test
    void shouldRecordDifferentStrategiesPerEntity() {

        final ErasureReport report = ErasureReport.complete(SUBJECT, ERASED_AT, ERASED_BY,
            List.of(ErasedEntity.of(CUSTOMER, CUSTOMER_ROWS, ErasureStrategy.CRYPTO_SHRED),
                ErasedEntity.of("Lead", CUSTOMER_ROWS, ErasureStrategy.HARD_DELETE)));

        assertThat(report.erased()).extracting(ErasedEntity::strategy)
            .containsExactly(ErasureStrategy.CRYPTO_SHRED, ErasureStrategy.HARD_DELETE);
    }

    @Test
    void shouldAllowNullPrincipalWhenErasureRanUnauthenticated() {

        final ErasureReport report = ErasureReport.complete(SUBJECT, ERASED_AT, null, List.of());

        assertThat(report.erasedBy()).isNull();
    }

    @Test
    void shouldNotReflectLaterMutationOfTheSourceList() {

        final List<ErasedEntity> source = new ArrayList<>();
        source.add(ErasedEntity.of(CUSTOMER, CUSTOMER_ROWS, ErasureStrategy.ANONYMIZE));
        final ErasureReport report = ErasureReport.complete(SUBJECT, ERASED_AT, ERASED_BY, source);

        source.add(ErasedEntity.of(ORDER, ORDER_ROWS, ErasureStrategy.ANONYMIZE));

        assertThat(report.erased()).hasSize(1);
    }

    @Test
    void shouldRejectNegativeRowCount() {

        assertThatThrownBy(() -> ErasedEntity.of(CUSTOMER, -1L, ErasureStrategy.ANONYMIZE))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("rowCount");
    }
}

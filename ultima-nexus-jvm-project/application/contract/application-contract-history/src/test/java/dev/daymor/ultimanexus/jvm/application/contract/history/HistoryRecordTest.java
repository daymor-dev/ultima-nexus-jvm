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

package dev.daymor.ultimanexus.jvm.application.contract.history;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link HistoryRecord}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HistoryRecordTest {

    /** The audited entity the recorded revisions belong to. */
    private static final AuditedRef REF = AuditedRef.of("Order", "019f8d62-74b2-7941-8ace-2fa3ae1b7cfa", "acme");

    /** The principal recorded as the changer. */
    private static final String CHANGED_BY = "alice";

    /** The revision number used across the tests. */
    private static final long REVISION = 2L;

    /** The instant every recorded revision commits at. */
    private static final Instant CHANGED_AT = Instant.parse("2026-07-24T10:15:30Z");

    /** The field name whose value the tests record. */
    private static final String REFERENCE_FIELD = "reference";

    /** The field name the tests clear to prove a null value is recordable. */
    private static final String CLEARED_FIELD = "counterparty";

    /** The recorded value of {@link #REFERENCE_FIELD}. */
    private static final String REFERENCE_VALUE = "ORD-1002";

    /** A third field name, proving order is preserved beyond two entries. */
    private static final String AMOUNT_FIELD = "amount";

    /** The value a later mutation of the source map tries to smuggle into a recorded revision. */
    private static final String TAMPERED = "TAMPERED";

    @Test
    void shouldExposeRecordedStateWhenCreatedWithFieldValues() {

        // Arrange
        final Map<String, @Nullable Object> state = Map.of(REFERENCE_FIELD, REFERENCE_VALUE);

        // Act
        final HistoryRecord record = HistoryRecord.of(REF, REVISION, EventType.UPDATED, CHANGED_BY, CHANGED_AT, state);

        // Assert
        assertThat(record.ref()).isEqualTo(REF);
        assertThat(record.entityType()).isEqualTo(REF.entityType());
        assertThat(record.entityId()).isEqualTo(REF.entityId());
        assertThat(record.tenant()).isEqualTo(REF.tenant());
        assertThat(record.revision()).isEqualTo(REVISION);
        assertThat(record.kind()).isEqualTo(EventType.UPDATED);
        assertThat(record.changedBy()).isEqualTo(CHANGED_BY);
        assertThat(record.changedAt()).isEqualTo(CHANGED_AT);
        assertThat(record.state()).containsExactlyEntriesOf(state);
    }

    @Test
    void shouldRecordEmptyStateWhenCreatedWithoutFieldValues() {

        // Act
        final HistoryRecord record = HistoryRecord.of(REF, REVISION, EventType.DELETED, CHANGED_BY, CHANGED_AT);

        // Assert
        assertThat(record.kind()).isEqualTo(EventType.DELETED);
        assertThat(record.state()).isEmpty();
    }

    @Test
    void shouldAcceptNullChangedByWhenWriteHappensOutsideAnAuthenticatedContext() {

        // Act
        final HistoryRecord record = HistoryRecord.of(REF, 1L, EventType.CREATED, null, CHANGED_AT, Map.of());

        // Assert
        assertThat(record.changedBy()).isNull();
    }

    @Test
    void shouldPreserveDeclarationOrderWhenStateIsRecorded() {

        // Arrange
        final Map<String, @Nullable Object> state = new LinkedHashMap<>();
        state.put(REFERENCE_FIELD, REFERENCE_VALUE);
        state.put(AMOUNT_FIELD, "42");
        state.put(CLEARED_FIELD, "ACME");

        // Act
        final HistoryRecord record = HistoryRecord.of(REF, REVISION, EventType.UPDATED, CHANGED_BY, CHANGED_AT, state);

        // Assert
        assertThat(record.state().keySet()).containsExactly(REFERENCE_FIELD, AMOUNT_FIELD, CLEARED_FIELD);
    }

    @Test
    void shouldRecordNullValueWhenFieldWasCleared() {

        // Arrange
        final Map<String, @Nullable Object> state = new LinkedHashMap<>();
        state.put(CLEARED_FIELD, null);

        // Act
        final HistoryRecord record = HistoryRecord.of(REF, REVISION, EventType.UPDATED, CHANGED_BY, CHANGED_AT, state);

        // Assert
        assertThat(record.state()).containsEntry(CLEARED_FIELD, null);
    }

    @Test
    void shouldNotReflectLaterSourceMutationWhenStateWasCopiedDefensively() {

        // Arrange
        final Map<String, @Nullable Object> state = new LinkedHashMap<>();
        state.put(REFERENCE_FIELD, REFERENCE_VALUE);
        final HistoryRecord record = HistoryRecord.of(REF, REVISION, EventType.UPDATED, CHANGED_BY, CHANGED_AT, state);

        // Act
        state.put(REFERENCE_FIELD, TAMPERED);

        // Assert
        assertThat(record.state()).containsEntry(REFERENCE_FIELD, REFERENCE_VALUE);
    }

    @Test
    void shouldRejectMutationWhenRecordedStateIsModified() {

        // Arrange
        final HistoryRecord record = HistoryRecord.of(REF, REVISION, EventType.UPDATED, CHANGED_BY, CHANGED_AT,
            Map.of(REFERENCE_FIELD, REFERENCE_VALUE));
        final Map<String, @Nullable Object> state = record.state();

        // Act + Assert
        assertThatThrownBy(() -> state.put(REFERENCE_FIELD, TAMPERED))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldRejectCreationWhenRequiredComponentIsNull() {

        // Arrange
        final Map<String, @Nullable Object> state = Map.of();
        final List<Runnable> creations = new ArrayList<>();
        creations.add(() -> HistoryRecord.of(null, REVISION, EventType.UPDATED, CHANGED_BY, CHANGED_AT, state));
        creations.add(() -> HistoryRecord.of(REF, REVISION, null, CHANGED_BY, CHANGED_AT, state));
        creations.add(() -> HistoryRecord.of(REF, REVISION, EventType.UPDATED, CHANGED_BY, null, state));
        creations.add(() -> HistoryRecord.of(REF, REVISION, EventType.UPDATED, CHANGED_BY, CHANGED_AT, null));

        // Act + Assert
        for (final Runnable creation: creations) {

            assertThatNullPointerException().isThrownBy(creation::run);
        }
    }
}

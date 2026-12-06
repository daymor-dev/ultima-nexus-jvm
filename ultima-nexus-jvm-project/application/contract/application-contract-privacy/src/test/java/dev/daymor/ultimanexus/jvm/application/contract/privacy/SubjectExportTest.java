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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SubjectExport} and {@link SubjectRecord}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SubjectExportTest {

    /** The subject entity type. */
    private static final String CUSTOMER = "Customer";

    /** The related entity type. */
    private static final String ORDER = "Order";

    /** The subject row identifier. */
    private static final String CUSTOMER_ID = "cust-1";

    /** A personal field name. */
    private static final String EMAIL = "email";

    /** A personal field name that may be absent. */
    private static final String PHONE = "phone";

    /** A personal field name. */
    private static final String FULL_NAME = "fullName";

    /** The subject's email value. */
    private static final String EMAIL_VALUE = "alice@example.com";

    /** The subject the exports answer for. */
    private static final SubjectRef SUBJECT = SubjectRef.of(CUSTOMER, CUSTOMER_ID);

    /** A fixed snapshot instant. */
    private static final Instant GENERATED_AT = Instant.parse("2026-08-01T12:00:00Z");

    @Test
    void shouldBeEmptyWhenApplicationHoldsNothingAboutTheSubject() {

        final SubjectExport export = SubjectExport.empty(SUBJECT, GENERATED_AT);

        assertThat(export.isEmpty()).isTrue();
        assertThat(export.records()).isEmpty();
    }

    @Test
    void shouldCarryRecordsAcrossSeveralEntities() {

        final SubjectExport export = SubjectExport.of(SUBJECT, GENERATED_AT,
            List.of(SubjectRecord.of(CUSTOMER, CUSTOMER_ID, Map.of(EMAIL, EMAIL_VALUE)),
                SubjectRecord.of(ORDER, "ord-9", Map.of("deliveryAddress", "12 Rue de la Paix"))));

        assertThat(export.isEmpty()).isFalse();
        assertThat(export.records()).extracting(SubjectRecord::entityType).containsExactly(CUSTOMER, ORDER);
    }

    @Test
    void shouldKeepFieldDeclarationOrderInRecordValues() {

        final Map<String, Object> ordered = new LinkedHashMap<>();
        ordered.put(EMAIL, EMAIL_VALUE);
        ordered.put(FULL_NAME, "Alice");
        ordered.put(PHONE, "+81-3-0000-0000");

        final SubjectRecord record = SubjectRecord.of(CUSTOMER, CUSTOMER_ID, ordered);

        assertThat(record.values().keySet()).containsExactly(EMAIL, FULL_NAME, PHONE);
    }

    @Test
    void shouldAcceptNullValueWhenPersonalFieldWasNeverSupplied() {

        final Map<String, Object> values = new LinkedHashMap<>();
        values.put(EMAIL, EMAIL_VALUE);
        values.put(PHONE, null);

        final SubjectRecord record = SubjectRecord.of(CUSTOMER, CUSTOMER_ID, values);

        assertThat(record.values()).containsEntry(PHONE, null);
    }

    @Test
    void shouldRejectMutationOfExportedRecords() {

        final SubjectExport export
            = SubjectExport.of(SUBJECT, GENERATED_AT, List.of(SubjectRecord.of(CUSTOMER, CUSTOMER_ID, Map.of())));

        assertThatThrownBy(() -> export.records().add(SubjectRecord.of(ORDER, "ord-1", Map.of())))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldRejectBlankEntityTypeOnRecord() {

        assertThatThrownBy(() -> SubjectRecord.of(" ", CUSTOMER_ID, Map.of()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("entityType");
    }
}

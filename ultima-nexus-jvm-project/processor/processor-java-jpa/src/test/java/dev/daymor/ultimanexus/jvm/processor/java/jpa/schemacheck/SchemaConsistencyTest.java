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

package dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SchemaConsistency}: every difference startup
 * validation or the first insert would hit, all reported at once.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SchemaConsistencyTest {

    /** The table both sides declare. */
    private static final String PAYMENT = "payment";

    /** The key column. */
    private static final String ID = "id";

    /** The declared sequence. */
    private static final String SEQUENCE = "payment_seq";

    /** The allocation size the mapping reserves. */
    private static final long ALLOCATION_SIZE = 50L;

    /** A text column both sides declare. */
    private static final String NOTE = "note";

    /** A timestamp column both sides declare. */
    private static final String PAID_AT = "paid_at";

    /** The unbounded text type. */
    private static final String TEXT_TYPE = "text";

    /** A 64-bit integer column. */
    private static final SchemaSnapshot.Column BIGINT
        = new SchemaSnapshot.Column("bigint", SqlTypeFamily.BIGINT, false, false);

    /** A text column. */
    private static final SchemaSnapshot.Column TEXT
        = new SchemaSnapshot.Column("varchar(255)", SqlTypeFamily.TEXT, false, false);

    @Test
    void shouldReportNothingWhenMigrationCreatesEveryMappedObject() {

        // Arrange
        final SchemaSnapshot mapped = SchemaSnapshot.builder()
            .column(PAYMENT, ID, BIGINT)
            .column(PAYMENT, NOTE, TEXT)
            .sequence(SEQUENCE, ALLOCATION_SIZE)
            .build();
        final SchemaSnapshot migrated = SchemaSnapshot.builder()
            .column(PAYMENT, ID, new SchemaSnapshot.Column("int8", SqlTypeFamily.BIGINT, false, false))
            .column(PAYMENT, NOTE, new SchemaSnapshot.Column(TEXT_TYPE, SqlTypeFamily.TEXT, false, false))
            .column(PAYMENT, "legacy", new SchemaSnapshot.Column(TEXT_TYPE, SqlTypeFamily.TEXT, false, false))
            .sequence(SEQUENCE, ALLOCATION_SIZE)
            .build();

        // Act
        final List<SchemaMismatch> mismatches = SchemaConsistency.compare(mapped, migrated);

        // Assert
        assertThat(mismatches).as("a nullable column only the migration creates is never read").isEmpty();
    }

    @Test
    void shouldReportEveryMismatchInOneMessageWhenSeveralObjectsDiffer() {

        // Arrange
        final SchemaSnapshot mapped = SchemaSnapshot.builder()
            .unresolved("field Payment.meta has type java.util.Map<java.lang.String, java.lang.String>, which "
                + "the provider cannot store in a column unless the mapping declares a column type")
            .column(PAYMENT, ID, new SchemaSnapshot.Column(BIGINT.declaredType(), SqlTypeFamily.BIGINT, true, false))
            .column(PAYMENT, NOTE, TEXT)
            .column(PAYMENT, PAID_AT,
                new SchemaSnapshot.Column("timestamp(6) with time zone", SqlTypeFamily.TIMESTAMP_WITH_ZONE, false,
                    false))
            .column("payment_details", ID, BIGINT)
            .sequence(SEQUENCE, ALLOCATION_SIZE)
            .sequence("refund_seq", ALLOCATION_SIZE)
            .build();
        final SchemaSnapshot migrated = SchemaSnapshot.builder()
            .column(PAYMENT, ID, BIGINT)
            .column(PAYMENT, PAID_AT, new SchemaSnapshot.Column("date", SqlTypeFamily.DATE, false, false))
            .column(PAYMENT, "owner_id", new SchemaSnapshot.Column("uuid", SqlTypeFamily.UUID, false, true))
            .sequence(SEQUENCE, 1L)
            .build();

        // Act
        final List<SchemaMismatch> mismatches = SchemaConsistency.compare(mapped, migrated);

        // Assert
        assertThat(SchemaConsistency.describe(mismatches))
            .isEqualTo("The generated migration does not create the schema the generated JPA mapping expects "
                + "(8 mismatches); a database migrated with these scripts fails schema validation at startup:\n"
                + "  - mapping field Payment.meta has type java.util.Map<java.lang.String, java.lang.String>, "
                + "which the provider cannot store in a column unless the mapping declares a column type\n"
                + "  - column payment.id is a key the mapping expects the database to generate, but the migration "
                + "creates it without an identity default, so every insert fails\n"
                + "  - column payment.note is mapped as varchar(255) but the migration does not create it\n"
                + "  - column payment.paid_at is mapped as timestamp(6) with time zone but the migration creates it "
                + "as date\n"
                + "  - column payment.owner_id is created NOT NULL without a default by the migration, but the "
                + "mapping never writes it, so every insert fails\n"
                + "  - table payment_details is mapped but the migration does not create it\n"
                + "  - sequence payment_seq is mapped with allocationSize 50 but the migration creates it with "
                + "INCREMENT BY 1\n"
                + "  - sequence refund_seq is mapped with allocationSize 50 but the migration does not create it");
    }
}

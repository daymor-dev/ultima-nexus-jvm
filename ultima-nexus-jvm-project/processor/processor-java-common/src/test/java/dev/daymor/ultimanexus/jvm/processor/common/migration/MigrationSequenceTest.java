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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the sequences {@link MigrationWriter} creates: a sequence an
 * entity's identifiers are drawn from is created before the entity's table,
 * advancing by the increment the backend expects, once however many entities
 * share it, and not at all for an entity whose migration is disabled.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MigrationSequenceTest {

    /** The Flyway script directory prefix. */
    private static final String FLYWAY = MigrationWriter.FLYWAY_DIR + '/';

    /** The Liquibase changelog path. */
    private static final String CHANGELOG
        = MigrationWriter.LIQUIBASE_DIR + '/' + LiquibaseChangelogEmitter.CHANGELOG_FILE_NAME;

    /** The entity drawing its identifiers from the sequence. */
    private static final String PAYMENT = "Payment";

    /** The second entity sharing the sequence. */
    private static final String REFUND = "Refund";

    /** The scalar field of both entities. */
    private static final String AMOUNT = "amount";

    /** The shared sequence name. */
    private static final String PAYMENT_SEQ = "payment_seq";

    /** The increment the backend reserves identifiers by. */
    private static final long INCREMENT = 50;

    /** The first entity's script. */
    private static final String PAYMENT_SCRIPT = FLYWAY + "V001__create_payments.sql";

    /** The second entity's script. */
    private static final String REFUND_SCRIPT = FLYWAY + "V002__create_refunds.sql";

    /** The statement creating the shared sequence. */
    private static final String CREATE_SEQUENCE = "CREATE SEQUENCE payment_seq START WITH 1 INCREMENT BY 50;\n";

    /** The first entity's table. */
    private static final String PAYMENT_TABLE = """
                                                CREATE TABLE payments (
                                                  id uuid not null,
                                                  amount varchar not null,
                                                  PRIMARY KEY (id)
                                                );
                                                """;

    /** The second entity's table. */
    private static final String REFUND_TABLE = """
                                               CREATE TABLE refunds (
                                                 id uuid not null,
                                                 amount varchar not null,
                                                 PRIMARY KEY (id)
                                               );
                                               """;

    /** The directive of an entity whose migration is not generated. */
    private static final MigrationDirective DISABLED
        = new MigrationDirective(false, null, "", "", List.of(), List.of());

    @Test
    void shouldCreateSequenceBeforeTableWhenEntityDrawsIdFromSequence() {

        // Arrange
        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        writer.addEntity(MigrationFixtures.entity(PAYMENT, AMOUNT), MigrationDirective.defaults(),
            drawingFrom(PAYMENT_SEQ, INCREMENT));

        // Act
        final Map<String, String> scripts = write(writer);

        // Assert
        assertThat(scripts).containsOnlyKeys(PAYMENT_SCRIPT);
        assertThat(scripts.get(PAYMENT_SCRIPT)).isEqualTo(CREATE_SEQUENCE + PAYMENT_TABLE);
    }

    @Test
    void shouldCreateSequenceInChangesetBeforeTableWhenProviderIsLiquibase() {

        // Arrange
        final MigrationWriter writer = new MigrationWriter(MigrationProvider.LIQUIBASE);
        writer.addEntity(MigrationFixtures.entity(PAYMENT, AMOUNT), MigrationDirective.defaults(),
            drawingFrom(PAYMENT_SEQ, INCREMENT));

        // Act
        final Map<String, String> scripts = write(writer);

        // Assert
        assertThat(scripts).containsOnlyKeys(CHANGELOG);
        assertThat(scripts.get(CHANGELOG)).isEqualTo("--liquibase formatted sql\n\n"
            + "--changeset ultima-nexus:create_sequence_payment_seq\n"
            + CREATE_SEQUENCE
            + '\n'
            + "--changeset ultima-nexus:payments\n"
            + PAYMENT_TABLE
            + '\n');
    }

    @Test
    void shouldCreateSharedSequenceOnceWithFirstIncrementWhenTwoEntitiesDrawFromIt() {

        // Arrange
        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        writer.addEntity(MigrationFixtures.entity(PAYMENT, AMOUNT), MigrationDirective.defaults(),
            drawingFrom(PAYMENT_SEQ, INCREMENT));
        writer.addEntity(MigrationFixtures.entity(REFUND, AMOUNT), MigrationDirective.defaults(),
            drawingFrom(PAYMENT_SEQ, 1));

        // Act
        final Map<String, String> scripts = write(writer);

        // Assert
        assertThat(scripts).containsOnlyKeys(PAYMENT_SCRIPT, REFUND_SCRIPT);
        assertThat(scripts.get(PAYMENT_SCRIPT)).isEqualTo(CREATE_SEQUENCE + PAYMENT_TABLE);
        assertThat(scripts.get(REFUND_SCRIPT)).isEqualTo(REFUND_TABLE);
    }

    @Test
    void shouldCreateSharedSequenceWithEnabledEntityWhenFirstEntityIsDisabled() {

        // Arrange
        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        writer.addEntity(MigrationFixtures.entity(REFUND, AMOUNT), DISABLED, drawingFrom(PAYMENT_SEQ, 1));
        writer.addEntity(MigrationFixtures.entity(PAYMENT, AMOUNT), MigrationDirective.defaults(),
            drawingFrom(PAYMENT_SEQ, INCREMENT));

        // Act
        final Map<String, String> scripts = write(writer);

        // Assert
        assertThat(scripts).containsOnlyKeys(PAYMENT_SCRIPT);
        assertThat(scripts.get(PAYMENT_SCRIPT)).isEqualTo(CREATE_SEQUENCE + PAYMENT_TABLE);
    }

    @Test
    void shouldCreateNoSequenceWhenEntityDrawsIdFromNone() {

        // Arrange
        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        writer.addEntity(MigrationFixtures.entity(PAYMENT, AMOUNT), MigrationDirective.defaults(),
            RelationalMapping.of(List.of(), List.of()));

        // Act
        final Map<String, String> scripts = write(writer);

        // Assert
        assertThat(scripts).containsOnlyKeys(PAYMENT_SCRIPT);
        assertThat(scripts.get(PAYMENT_SCRIPT)).isEqualTo(PAYMENT_TABLE);
    }

    @Test
    void shouldCreateSequenceInEntitySchemaWhenDirectiveNamesSchema() {

        // Arrange
        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        writer.addEntity(MigrationFixtures.entity(PAYMENT, AMOUNT),
            new MigrationDirective(true, null, "", "billing", List.of(), List.of()),
            drawingFrom(PAYMENT_SEQ, INCREMENT));

        // Act
        final Map<String, String> scripts = write(writer);

        // Assert
        assertThat(scripts.get(PAYMENT_SCRIPT)).startsWith(
            "CREATE SEQUENCE billing.payment_seq START WITH 1 INCREMENT BY 50;\n" + "CREATE TABLE billing.payments (");
    }

    private static RelationalMapping drawingFrom(final String sequence, final long increment) {

        return new RelationalMapping(List.of(), List.of(), Map.of(), List.of(),
            List.of(new RelationalMapping.Sequence(sequence, increment)));
    }

    private static Map<String, String> write(final MigrationWriter writer) {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        writer.writeIfNotEmpty(environment);
        return environment.recorded().writtenResources();
    }
}

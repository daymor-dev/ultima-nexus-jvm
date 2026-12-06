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

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import dev.daymor.ultimanexus.jvm.infrastructure.account.store.AccountStoreSchema;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorIndexType;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorMetric;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSchema;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.event.outbox.OutboxSchema;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.store.FlagStoreSchema;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.statemachine.TransitionHistorySchema;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fails when a framework module changes the table it writes through and the migration chain does not follow: each
 * script the chain creates a table with must be the statements the owning module runs itself.
 *
 * <p>
 * The framework modules are test dependencies of this module for that reason alone: the ones whose statements the
 * test calls are on its compile classpath, the others only supply their script as a classpath resource. A module
 * that changes its table breaks the matching test here, and the change is then made as a script of its own, never an
 * edit of one a database may have applied (see {@link FrameworkScriptsGoldenTest}).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrameworkTablesDriftTest {

    /** The job queue script inside its module. */
    private static final String JOB_RESOURCE = "dev/daymor/ultimanexus/jvm/infrastructure/spring/job/job-schema.sql";

    /** The webhook script inside its module. */
    private static final String WEBHOOK_RESOURCE
        = "dev/daymor/ultimanexus/jvm/infrastructure/spring/webhook/webhook-schema.sql";

    /** The AI usage script inside its module. */
    private static final String AI_USAGE_RESOURCE
        = "dev/daymor/ultimanexus/jvm/infrastructure/r2dbc/aiquota/ai-usage-schema.sql";

    /** The saga log script inside its module. */
    private static final String SAGA_RESOURCE
        = "dev/daymor/ultimanexus/jvm/infrastructure/spring/saga/jpa/saga-log-schema.sql";

    /** The entity history script inside the JPA module. */
    private static final String JPA_HISTORY_RESOURCE
        = "dev/daymor/ultimanexus/jvm/infrastructure/spring/history/jpa/entity-history-schema.sql";

    /** The entity history script inside the R2DBC module. */
    private static final String R2DBC_HISTORY_RESOURCE
        = "dev/daymor/ultimanexus/jvm/infrastructure/r2dbc/history/entity-history-schema.sql";

    /** The subject key script inside its module. */
    private static final String SUBJECT_KEY_RESOURCE
        = "dev/daymor/ultimanexus/jvm/infrastructure/spring/privacy/jpa/subject-key-schema.sql";

    /**
     * Reduces a script to its statements: layout and comments are not compared.
     *
     * @param  sql the script.
     * @return     the statements, with single spaces and none around punctuation.
     */
    private static String normalized(final String sql) {

        return sql.lines()
            .filter(line -> !line.strip().startsWith("--"))
            .reduce("", (all, line) -> all + ' ' + line)
            .replaceAll("\\s+", " ")
            .replaceAll(" ?([(),;]) ?", "$1")
            .strip();
    }

    private static String shipped(final String resource) {

        return FrameworkTables.read(resource);
    }

    private static String ownedBy(final String location) throws IOException {

        try (InputStream stream = Thread.currentThread().getContextClassLoader().getResourceAsStream(location)) {

            assertThat(stream).as("the module's own script %s", location).isNotNull();
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    static Stream<Arguments> pgvectorShapes() {

        return Stream.of(PgVectorMetric.values())
            .flatMap(metric -> Stream.of(PgVectorIndexType.values()).map(index -> Arguments.of(metric, index)));
    }

    @Test
    void shouldNameClassesTheModulesStillHave() {

        for (final String identifier: FrameworkTables.identifiers()) {

            final boolean found = FrameworkTables.storeClasses(identifier)
                .stream()
                .anyMatch(name -> Thread.currentThread()
                    .getContextClassLoader()
                    .getResource(name.replace('.', '/') + ".class")
                    != null);

            assertThat(found).as("a store class of %s that auto selection detects", identifier).isTrue();
        }
    }

    @Test
    void shouldCreateTheFeatureFlagTableTheStoresUse() {

        assertThat(normalized(shipped("feature_flag_override"))).isEqualTo(normalized(FlagStoreSchema.script()));
    }

    @Test
    void shouldCreateTheTransitionHistoryTableThePortsAppendTo() {

        assertThat(normalized(shipped("transition_history"))).isEqualTo(normalized(TransitionHistorySchema.script()));
    }

    @Test
    void shouldCreateTheBackgroundJobTableTheQueueUses() throws IOException {

        assertThat(shipped("background_job") + "\n" + shipped("background_job_tenant"))
            .isEqualTo(ownedBy(JOB_RESOURCE));
    }

    @Test
    void shouldCreateTheWebhookTablesTheDeliveryLoopUses() throws IOException {

        assertThat(shipped("webhook")).isEqualTo(ownedBy(WEBHOOK_RESOURCE));
    }

    @Test
    void shouldCreateTheSagaLogTablesTheOrchestratorRecordsInto() throws IOException {

        assertThat(shipped("saga_log")).isEqualTo(ownedBy(SAGA_RESOURCE));
    }

    @Test
    void shouldCreateTheEntityHistoryTableOfBothHistoryBackends() throws IOException {

        assertThat(shipped("entity_history")).isEqualTo(ownedBy(JPA_HISTORY_RESOURCE))
            .isEqualTo(ownedBy(R2DBC_HISTORY_RESOURCE));
    }

    @Test
    void shouldCreateTheSubjectKeyTableTheCryptoShredReads() throws IOException {

        assertThat(shipped("subject_key")).isEqualTo(ownedBy(SUBJECT_KEY_RESOURCE));
    }

    @Test
    void shouldCreateTheAiUsageTableTheQuotaCounts() throws IOException {

        assertThat(shipped("ultima_ai_usage")).isEqualTo(ownedBy(AI_USAGE_RESOURCE));
    }

    @Test
    void shouldCreateTheOutboxTableTheRelayDrains() {

        assertThat(normalized(shipped("un_event_outbox"))).isEqualTo(normalized(OutboxSchema.createTableSql() + ";"));
    }

    @Test
    void shouldCreateTheAccountTablesBothAccountStoresUse() {

        assertThat(shipped("account") + "\n" + shipped("account_sign_in_index")).isEqualTo(AccountStoreSchema.script());
    }

    @ParameterizedTest
    @MethodSource("pgvectorShapes")
    void shouldCreateThePgvectorTableTheStoreCreatesForEveryMetricAndIndex(
        final PgVectorMetric metric, final PgVectorIndexType index) {

        final PgVectorSettings settings = new PgVectorSettings("track_vector", 1536, metric, index, "model");
        final FrameworkSelection selection = FrameworkTables.select(Map.of(FrameworkTables.OPTION,
            FrameworkTables.PGVECTOR, FrameworkTables.PGVECTOR_TABLE_OPTION, settings.table(),
            FrameworkTables.PGVECTOR_DIMENSION_OPTION, "1536", FrameworkTables.PGVECTOR_METRIC_OPTION, metric.name(),
            FrameworkTables.PGVECTOR_INDEX_OPTION, index.name()), name -> false);

        assertThat(selection.problems()).isEmpty();
        assertThat(selection.scripts()).extracting(FrameworkScript::name)
            .containsExactly("create_track_vector", "add_track_vector_tenant");
        assertThat(selection.scripts().getFirst().sql() + selection.scripts().getLast().sql())
            .isEqualTo(PgVectorSchema.script(settings));
    }
}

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

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the pgvector script of {@link FrameworkTables}: the dimension it requires and the options that shape
 * it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrameworkTablesPgvectorTest {

    /** The token selecting nothing. */
    private static final String NONE = "none";

    /** A pgvector table named by the build. */
    private static final String TRACK_VECTOR = "track_vector";

    private static FrameworkSelection select(final String option, final Set<String> classpath) {

        return FrameworkTables.select(Map.of(FrameworkTables.OPTION, option), classpath::contains);
    }

    @Test
    void shouldRequireThePgvectorDimension() {

        final FrameworkSelection selection = select(FrameworkTables.PGVECTOR, Set.of());

        assertThat(selection.scripts()).isEmpty();
        assertThat(selection.problems()).singleElement()
            .satisfies(problem -> assertThat(problem).contains(FrameworkTables.PGVECTOR_DIMENSION_OPTION)
                .contains("1 to 16000"));
    }

    @Test
    void shouldRefuseDimensionBeyondWhatPgvectorStores() {

        final FrameworkSelection selection = FrameworkTables.select(Map.of(FrameworkTables.OPTION,
            FrameworkTables.PGVECTOR, FrameworkTables.PGVECTOR_DIMENSION_OPTION, "16001"), name -> false);

        assertThat(selection.scripts()).isEmpty();
        assertThat(selection.problems()).hasSize(1);
    }

    @Test
    void shouldRenderTheDefaultPgvectorScriptTheStoreRuns() {

        final FrameworkSelection selection = FrameworkTables.select(
            Map.of(FrameworkTables.OPTION, FrameworkTables.PGVECTOR, FrameworkTables.PGVECTOR_DIMENSION_OPTION, "768"),
            name -> false);

        assertThat(selection.problems()).isEmpty();
        assertThat(selection.scripts()).hasSize(2).first().satisfies(script -> {

            assertThat(script.name()).isEqualTo("create_embedding_store");
            assertThat(script.tables()).containsExactly("embedding_store");
            assertThat(script.sql()).isEqualTo("CREATE EXTENSION IF NOT EXISTS vector;\n"
                + "CREATE TABLE IF NOT EXISTS embedding_store (id text NOT NULL, model text NOT NULL, content text NOT "
                + "NULL, metadata jsonb NOT NULL DEFAULT '{}'::jsonb, embedding vector(768) NOT NULL, PRIMARY KEY "
                + "(model, id));\n"
                + "CREATE INDEX IF NOT EXISTS embedding_store_embedding_idx ON embedding_store USING hnsw (embedding "
                + "vector_cosine_ops);\n");
        });
    }

    @Test
    void shouldShapeThePgvectorScriptByItsOptions() {

        final FrameworkSelection selection = FrameworkTables
            .select(Map.of(FrameworkTables.OPTION, FrameworkTables.PGVECTOR, FrameworkTables.PGVECTOR_DIMENSION_OPTION,
                "1536", FrameworkTables.PGVECTOR_TABLE_OPTION, TRACK_VECTOR, FrameworkTables.PGVECTOR_METRIC_OPTION,
                "EUCLIDEAN", FrameworkTables.PGVECTOR_INDEX_OPTION, "ivfflat"), name -> false);

        assertThat(selection.problems()).isEmpty();
        assertThat(selection.scripts()).hasSize(2).first().satisfies(script -> {

            assertThat(script.name()).isEqualTo("create_track_vector");
            assertThat(script.sql()).contains("CREATE TABLE IF NOT EXISTS track_vector (")
                .contains("embedding vector(1536) NOT NULL")
                .contains("CREATE INDEX IF NOT EXISTS track_vector_embedding_idx ON track_vector USING ivfflat "
                    + "(embedding vector_l2_ops);");
        });
    }

    @Test
    void shouldCreateNoIndexWhenThePgvectorIndexIsNone() {

        final FrameworkSelection selection = FrameworkTables
            .select(Map.of(FrameworkTables.OPTION, FrameworkTables.PGVECTOR, FrameworkTables.PGVECTOR_DIMENSION_OPTION,
                "8", FrameworkTables.PGVECTOR_INDEX_OPTION, NONE), name -> false);

        assertThat(selection.scripts()).first()
            .satisfies(script -> assertThat(script.sql()).doesNotContain("CREATE INDEX").endsWith(");\n"));
    }

    @Test
    void shouldFollowTheCreatingScriptWithTheTenantColumnAsOneBlock() {

        final FrameworkSelection selection = FrameworkTables
            .select(Map.of(FrameworkTables.OPTION, FrameworkTables.PGVECTOR, FrameworkTables.PGVECTOR_DIMENSION_OPTION,
                "8", FrameworkTables.PGVECTOR_TABLE_OPTION, TRACK_VECTOR), name -> false);

        assertThat(selection.scripts()).last().satisfies(script -> {

            assertThat(script.name()).isEqualTo("add_track_vector_tenant");
            assertThat(script.tables()).containsExactly(TRACK_VECTOR);
            assertThat(script.block()).isTrue();
            assertThat(script.sql()).startsWith("DO $$")
                .contains("to_regclass('track_vector')")
                .contains("ALTER TABLE track_vector ADD PRIMARY KEY (model, tenant, id);")
                .endsWith("END $$;\n")
                .doesNotContain("${table}");
        });
        assertThat(new LiquibaseChangelogEmitter().frameworkChangeset(selection.scripts().getLast()).attributes())
            .isEqualTo("splitStatements:false");
        assertThat(new LiquibaseChangelogEmitter().frameworkChangeset(selection.scripts().getFirst()).attributes())
            .isEmpty();
    }

    @Test
    void shouldRefusePgvectorTableThatIsNotPlainIdentifier() {

        final FrameworkSelection selection = FrameworkTables
            .select(Map.of(FrameworkTables.OPTION, FrameworkTables.PGVECTOR, FrameworkTables.PGVECTOR_DIMENSION_OPTION,
                "8", FrameworkTables.PGVECTOR_TABLE_OPTION, "x; DROP TABLE y"), name -> false);

        assertThat(selection.scripts()).isEmpty();
        assertThat(selection.problems()).singleElement()
            .satisfies(problem -> assertThat(problem).contains(FrameworkTables.PGVECTOR_TABLE_OPTION));
    }

    @Test
    void shouldRefuseAnUnknownPgvectorMetricAndIndex() {

        final FrameworkSelection selection = FrameworkTables.select(
            Map.of(FrameworkTables.OPTION, FrameworkTables.PGVECTOR, FrameworkTables.PGVECTOR_DIMENSION_OPTION, "8",
                FrameworkTables.PGVECTOR_METRIC_OPTION, "manhattan", FrameworkTables.PGVECTOR_INDEX_OPTION, "btree"),
            name -> false);

        assertThat(selection.scripts()).isEmpty();
        assertThat(selection.problems()).hasSize(2);
    }
}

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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the pgvector settings, DDL, statements and codec.
 *
 * @author Malcolm Rozé
 */
class PgVectorCoreTest {

    /** A table name used throughout. */
    private static final String TABLE = "embedding_store";

    /** A model used throughout. */
    private static final String MODEL = "model-a";

    /** The vector column type prefix. */
    private static final String VECTOR_TYPE = "vector(";

    /** Another model. */
    private static final String OTHER_MODEL = "model-b";

    /** The model parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The dimension used throughout. */
    private static final int DIMENSION = 3;

    /** The position of the index statement. */
    private static final int INDEX = 2;

    /** The number of statements of a table with an index. */
    private static final int STATEMENTS_WITH_INDEX = 4;

    /** A tenant. */
    private static final String ACME = "acme";

    /** A component of a test vector. */
    private static final float HALF = 0.5F;

    /** A similarity score. */
    private static final double SCORE = 0.75;

    /** A metadata key. */
    private static final String TOPIC = "topic";

    /** A metadata value. */
    private static final String PETS = "pets";

    /** The owner metadata key. */
    private static final String OWNER = "owner";

    /** A value that tries to break out of the statement. */
    private static final String INJECTION = "alice' OR '1'='1";

    /** The bound name of the first metadata key. */
    private static final String KEY0 = "metadataKey0";

    /** The bound name of the first metadata value. */
    private static final String VALUE0 = "metadataValue0";

    /** The ordering clause of the ranked selection. */
    private static final String ORDERED = "ORDER BY embedding <=> CAST(:embedding AS vector) LIMIT :topK";

    /** A document id. */
    private static final String DOC_ID = "doc-1";

    private static PgVectorSettings settings(final PgVectorMetric metric, final PgVectorIndexType index) {

        return new PgVectorSettings(TABLE, DIMENSION, metric, index, MODEL);
    }

    @Test
    void shouldRejectTableNameWhenNotPlainIdentifier() {

        assertThatThrownBy(() -> new PgVectorSettings("t; DROP TABLE x", DIMENSION, PgVectorMetric.COSINE,
            PgVectorIndexType.NONE, MODEL)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("identifier");
    }

    @Test
    void shouldRejectDimensionWhenOutOfRange() {

        assertThatThrownBy(() -> new PgVectorSettings(TABLE, 0, PgVectorMetric.COSINE, PgVectorIndexType.NONE, MODEL))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("dimension");
        assertThatThrownBy(() -> new PgVectorSettings(TABLE, PgVectorSettings.MAX_DIMENSION + 1, PgVectorMetric.COSINE,
            PgVectorIndexType.NONE, MODEL)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectModelWhenBlank() {

        assertThatThrownBy(
            () -> new PgVectorSettings(TABLE, DIMENSION, PgVectorMetric.COSINE, PgVectorIndexType.NONE, " "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(MODEL_PARAM);
    }

    @Test
    void shouldCreateExtensionTableAndHnswIndexWhenHnsw() {

        final List<String> statements
            = PgVectorSchema.statements(settings(PgVectorMetric.COSINE, PgVectorIndexType.HNSW));

        assertThat(statements).hasSize(STATEMENTS_WITH_INDEX);
        assertThat(statements.get(0)).isEqualTo("CREATE EXTENSION IF NOT EXISTS vector");
        assertThat(statements.get(1)).contains("embedding vector(" + DIMENSION + ") NOT NULL")
            .contains("PRIMARY KEY (model, id)");
        assertThat(statements.get(INDEX)).contains("USING hnsw (embedding vector_cosine_ops)");
        assertThat(statements.getLast()).startsWith("DO $$")
            .contains("ADD COLUMN tenant text NOT NULL DEFAULT ''")
            .contains("ADD PRIMARY KEY (model, tenant, id)");
    }

    @Test
    void shouldUseOperatorClassOfMetricWhenIvfflat() {

        final List<String> statements
            = PgVectorSchema.statements(settings(PgVectorMetric.EUCLIDEAN, PgVectorIndexType.IVFFLAT));

        assertThat(statements.get(INDEX)).contains("USING ivfflat (embedding vector_l2_ops)");
    }

    @Test
    void shouldCreateNoIndexWhenNone() {

        assertThat(PgVectorSchema.statements(settings(PgVectorMetric.INNER_PRODUCT, PgVectorIndexType.NONE)))
            .hasSize(STATEMENTS_WITH_INDEX - 1)
            .noneMatch(statement -> statement.contains("CREATE INDEX"));
    }

    @Test
    void shouldOrderByRawDistanceAndFilterByModelWhenSearching() {

        final String search = new PgVectorSql(settings(PgVectorMetric.COSINE, PgVectorIndexType.NONE)).search();

        assertThat(search).contains("WHERE model = :model AND tenant = :tenant")
            .contains(ORDERED)
            .contains("1 - (embedding <=> CAST(:embedding AS vector)) AS score")
            .contains("WHERE score >= :threshold");
    }

    @Test
    void shouldBindTheMetadataFilterInsideTheRankedSelectionWhenSearchingWithOne() {

        final PgVectorSql sql = new PgVectorSql(settings(PgVectorMetric.COSINE, PgVectorIndexType.HNSW));
        final PgVectorSql.Query query
            = sql.search(MetadataFilter.of(MetadataFilter.Condition.equalTo(OWNER, INJECTION)));

        assertThat(query.sql())
            .contains("model = :model AND tenant = :tenant AND (metadata ->> CAST(:metadataKey0 AS text))")
            .contains(ORDERED)
            .doesNotContain("alice");
        assertThat(query.parameters()).containsEntry(KEY0, OWNER)
            .containsEntry(VALUE0, INJECTION)
            .containsEntry(MODEL_PARAM, MODEL)
            .containsEntry(PgVectorSql.TENANT, PgVectorSql.SHARED);
    }

    @Test
    void shouldSearchLikeBeforeWhenTheFilterIsEmpty() {

        final PgVectorSql sql = new PgVectorSql(settings(PgVectorMetric.COSINE, PgVectorIndexType.NONE));

        assertThat(sql.search(MetadataFilter.none()).sql()).isEqualTo(sql.search());
    }

    @Test
    void shouldAskForIterativeScansOnlyForAnApproximateIndex() {

        assertThat(new PgVectorSql(settings(PgVectorMetric.COSINE, PgVectorIndexType.HNSW)).iterativeScan())
            .contains("SET LOCAL hnsw.iterative_scan = strict_order");
        assertThat(new PgVectorSql(settings(PgVectorMetric.COSINE, PgVectorIndexType.IVFFLAT)).iterativeScan())
            .contains("SET LOCAL ivfflat.iterative_scan = relaxed_order");
        assertThat(new PgVectorSql(settings(PgVectorMetric.COSINE, PgVectorIndexType.NONE)).iterativeScan()).isEmpty();
    }

    @Test
    void shouldScopeUpsertAndDeleteToModelWhenBuilt() {

        final PgVectorSql sql = new PgVectorSql(settings(PgVectorMetric.COSINE, PgVectorIndexType.NONE));

        assertThat(sql.upsert()).contains("(id, model, tenant, content, metadata, embedding)")
            .contains(":tenant")
            .contains("ON CONFLICT (model, tenant, id) DO UPDATE");
        assertThat(sql.delete()).contains("model = :model AND tenant = :tenant AND id IN (:ids)");
    }

    @Test
    void shouldRenderLiteralWhenDimensionMatches() {

        final PgVectorCodec codec = new PgVectorCodec(settings(PgVectorMetric.COSINE, PgVectorIndexType.NONE));

        assertThat(codec.vectorLiteral(HALF, 1.0F, 0.0F)).isEqualTo("[" + HALF + ",1.0,0.0]");
    }

    @Test
    void shouldFailWhenDimensionMismatches() {

        final PgVectorCodec codec = new PgVectorCodec(settings(PgVectorMetric.COSINE, PgVectorIndexType.NONE));

        assertThatThrownBy(() -> codec.vectorLiteral(1.0F, 2.0F)).isInstanceOf(AiClientException.class)
            .hasMessageContaining("2 dimensions")
            .hasMessageContaining(VECTOR_TYPE + DIMENSION + ")");
    }

    @Test
    void shouldRoundTripMetadataAndAddScoreWhenMappingHit() {

        final PgVectorCodec codec = new PgVectorCodec(settings(PgVectorMetric.COSINE, PgVectorIndexType.NONE));
        final String json = codec.metadataJson(Map.of(TOPIC, PETS));

        final VectorDocument hit
            = codec.toDocument(DOC_ID, "text", json, SCORE, MetadataFilter.none().withTenant(ACME));

        assertThat(hit.id()).isEqualTo(DOC_ID);
        assertThat(hit.tenant()).isEqualTo(ACME);
        assertThat(hit.metadata()).containsEntry(TOPIC, PETS).containsEntry(PgVectorCodec.SCORE_KEY, SCORE);
    }

    @Test
    void shouldNameThePostgresRequirementWhenDatabaseUnsupported() {

        assertThat(PgVectorSchema.unsupportedDatabaseMessage("H2")).contains("PostgreSQL").contains("'H2'");
    }

    @Test
    void shouldBindMetadataKeysAndValuesWhenBuildingIds() {

        final PgVectorSql sql = new PgVectorSql(settings(PgVectorMetric.COSINE, PgVectorIndexType.NONE));
        final String hostile = "x') OR ('1'='1";

        final PgVectorSql.Query query
            = sql.listIds(MetadataFilter.of(MetadataFilter.Condition.equalTo(hostile, hostile),
                MetadataFilter.Condition.notEquals(TOPIC, PETS), MetadataFilter.Condition.exists("a"),
                MetadataFilter.Condition.missing("b")));

        assertThat(query.sql()).doesNotContain(hostile)
            .contains("FROM " + TABLE)
            .contains("model = :model")
            .contains("IS DISTINCT FROM")
            .contains("jsonb_exists")
            .endsWith("ORDER BY id");
        assertThat(query.parameters()).containsEntry(MODEL_PARAM, MODEL)
            .containsEntry(KEY0, hostile)
            .containsEntry(VALUE0, hostile)
            .containsEntry("metadataValue1", PETS);
    }

    @Test
    void shouldRestrictToTheModelAndTheSharedRowsOnlyWhenFilterIsEmpty() {

        final PgVectorSql sql = new PgVectorSql(settings(PgVectorMetric.COSINE, PgVectorIndexType.NONE));

        final PgVectorSql.Query query = sql.count(MetadataFilter.none());

        assertThat(query.sql())
            .isEqualTo("SELECT count(*) FROM " + TABLE + " WHERE model = :model AND tenant = :tenant");
        assertThat(query.parameters()).containsOnlyKeys(MODEL_PARAM, PgVectorSql.TENANT);
    }

    @Test
    void shouldRejectConditionWhenValueDoesNotMatchOperator() {

        assertThatThrownBy(() -> new MetadataFilter.Condition(TOPIC, MetadataFilter.Operator.EQUALS, null))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MetadataFilter.Condition(TOPIC, MetadataFilter.Operator.EXISTS, PETS))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRefuseVectorsOfAnotherModelWhenModelDiffers() {

        final PgVectorCodec codec = new PgVectorCodec(settings(PgVectorMetric.COSINE, PgVectorIndexType.NONE));

        codec.requireModel(MODEL);

        assertThatThrownBy(() -> codec.requireModel(OTHER_MODEL)).isInstanceOf(AiClientException.class)
            .hasMessageContaining(MODEL)
            .hasMessageContaining(OTHER_MODEL);
    }

    @Test
    void shouldRenderScriptWhenStatementsAreJoined() {

        final PgVectorSettings settings = settings(PgVectorMetric.COSINE, PgVectorIndexType.HNSW);

        final String script = PgVectorSchema.script(settings);

        assertThat(script).startsWith("CREATE EXTENSION IF NOT EXISTS vector;\n")
            .contains(VECTOR_TYPE + DIMENSION + ")")
            .contains("vector_cosine_ops);\nDO $$")
            .endsWith("END IF; END $$;\n");
    }
}

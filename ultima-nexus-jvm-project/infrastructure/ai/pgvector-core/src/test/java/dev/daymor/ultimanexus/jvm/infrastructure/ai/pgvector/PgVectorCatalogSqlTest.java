/*
 * Copyright (C) 2026 daymor.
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

import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorCatalogPort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the paged id listing and the metadata reading of the pgvector catalog.
 *
 * @author Malcolm Rozé
 */
class PgVectorCatalogSqlTest {

    /** The size of a page of ids. */
    private static final int PAGE = 500;

    /** The parameter of the last id of the previous page. */
    private static final String AFTER = "after";

    /** The end of a page statement. */
    private static final String PAGED = "ORDER BY id LIMIT :limit";

    /** A tenant. */
    private static final String ACME = "acme";

    /** The model of the store. */
    private static final String MODEL = "model-a";

    /** The table shape. */
    private static final PgVectorSettings SETTINGS
        = new PgVectorSettings("embedding_store", 3, PgVectorMetric.COSINE, PgVectorIndexType.NONE, MODEL);

    /** The statements under test. */
    private final PgVectorSql sql = new PgVectorSql(SETTINGS);

    @Test
    void shouldPageAfterTheLastIdWithBoundParametersWhenListingPage() {

        final String hostile = "x') OR ('1'='1";

        final PgVectorSql.Query first = sql.listIds(MetadataFilter.none(), null, PAGE);
        final PgVectorSql.Query next = sql.listIds(MetadataFilter.none(), hostile, PAGE);

        assertThat(first.sql()).doesNotContain(":after").endsWith(PAGED);
        assertThat(first.parameters()).containsEntry("limit", PAGE).doesNotContainKey(AFTER);
        assertThat(next.sql()).doesNotContain(hostile).contains("id > :after").endsWith(PAGED);
        assertThat(next.parameters()).containsEntry(AFTER, hostile).containsEntry("model", MODEL);
    }

    @Test
    void shouldRefusePageOutsideItsBoundsWhenListingOrReading() {

        final List<String> tooMany = Collections.nCopies(VectorCatalogPort.MAX_PAGE + 1, "id");

        assertThatThrownBy(() -> sql.listIds(MetadataFilter.none(), null, 0))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sql.listIds(MetadataFilter.none(), null, VectorCatalogPort.MAX_PAGE + 1))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sql.metadataOf(tooMany)).isInstanceOf(IllegalArgumentException.class);
        assertThat(sql.metadataOf(List.of(ACME))).contains("model = :model AND tenant = :tenant AND id IN (:ids)");
    }

    @Test
    void shouldReadMetadataInStoredOrderWhenTextIsJson() {

        final PgVectorCodec codec = new PgVectorCodec(SETTINGS);

        assertThat(codec.metadataOf("{\"b\":\"2\",\"a\":1}")).containsExactly(Map.entry("b", "2"), Map.entry("a", 1));
        assertThat(codec.metadataOf(null)).isEmpty();
        assertThat(codec.metadataOf(" ")).isEmpty();
    }

    @Test
    void shouldConfineEveryReadToTheFiltersTenantWhenOneIsNamed() {

        final MetadataFilter acme = MetadataFilter.none().withTenant(ACME);

        assertThat(List.of(sql.search(acme), sql.listIds(acme), sql.listIds(acme, null, 1), sql.count(acme)))
            .allSatisfy(query -> {

                assertThat(query.sql()).contains("model = :model AND tenant = :tenant");
                assertThat(query.parameters()).containsEntry(PgVectorSql.TENANT, ACME);
            });
    }

    @Test
    void shouldReadTheSharedDocumentsOnlyWhenTheFilterNamesNoTenant() {

        assertThat(sql.count(MetadataFilter.none()).parameters()).containsEntry(PgVectorSql.TENANT, PgVectorSql.SHARED);
        assertThat(PgVectorSql.tenantValue(null)).isEqualTo(PgVectorSql.SHARED);
        assertThat(PgVectorSql.tenantValue(ACME)).isEqualTo(ACME);
    }
}

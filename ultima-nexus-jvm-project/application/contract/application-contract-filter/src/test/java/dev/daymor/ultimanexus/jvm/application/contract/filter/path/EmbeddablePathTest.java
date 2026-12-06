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

package dev.daymor.ultimanexus.jvm.application.contract.filter.path;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EmbeddablePath} factory and chaining
 * methods.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EmbeddablePathTest {

    /** Sample embeddable segment. */
    private static final String ADDRESS = "address";

    @Test
    void shouldBuildEmbeddablePathWithSegment() {

        final EmbeddablePath<Object> path = EmbeddablePath.of(ADDRESS);

        assertThat(path.segment()).isEqualTo(ADDRESS);
    }

    @Test
    void shouldChainScalarPathThroughEmbeddable() {

        final ScalarPath<String> chained = EmbeddablePath.<Object>of(ADDRESS).through(ScalarPath.<String>of("city"));

        assertThat(chained.path()).isEqualTo("address.city");
    }

    @Test
    void shouldChainNestedEmbeddableViaThrough() {

        final EmbeddablePath<Object> chained
            = EmbeddablePath.<Object>of(ADDRESS).through(EmbeddablePath.<Object>of("country"));

        assertThat(chained.segment()).isEqualTo("address.country");
    }

    @Test
    void shouldChainRelationPathThroughEmbeddable() {

        final RelationPath<Object> chained
            = EmbeddablePath.<Object>of(ADDRESS).through(RelationPath.<Object>singular("region"));

        assertThat(chained.segment()).isEqualTo("address.region");
        assertThat(chained.cardinality()).isEqualTo(RelationPath.Cardinality.SINGULAR);
    }
}

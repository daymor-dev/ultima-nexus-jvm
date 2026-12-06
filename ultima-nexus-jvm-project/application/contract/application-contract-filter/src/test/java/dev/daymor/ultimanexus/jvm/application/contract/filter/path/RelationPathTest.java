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

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RelationPath} factory methods, chaining
 * via {@code through(...)}, and collection-level operators —
 * including the cardinality guard rejecting collection ops on
 * singular relationships.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationPathTest {

    /** Sample collection relationship segment. */
    private static final String DEPARTMENTS = "departments";

    /** Sample singular relationship segment. */
    private static final String COMPANY = "company";

    /** Sample collection segment used by the {@code MEMBER_OF} test. */
    private static final String TAGS = "tags";

    /** Sample membership candidate. */
    private static final String PREMIUM = "premium";

    @Test
    void shouldBuildSingularRelationPathWithCorrectCardinality() {

        final RelationPath<Object> path = RelationPath.singular(COMPANY);

        assertThat(path.segment()).isEqualTo(COMPANY);
        assertThat(path.cardinality()).isEqualTo(RelationPath.Cardinality.SINGULAR);
    }

    @Test
    void shouldBuildCollectionRelationPathWithCorrectCardinality() {

        final RelationPath<Object> path = RelationPath.collection(DEPARTMENTS);

        assertThat(path.segment()).isEqualTo(DEPARTMENTS);
        assertThat(path.cardinality()).isEqualTo(RelationPath.Cardinality.COLLECTION);
    }

    @Test
    void shouldChainScalarPathThroughRelation() {

        final ScalarPath<String> chained
            = RelationPath.<Object>singular(COMPANY).through(ScalarPath.<String>of("name"));

        assertThat(chained.path()).isEqualTo("company.name");
    }

    @Test
    void shouldChainNestedRelationViaThrough() {

        final RelationPath<Object> chained
            = RelationPath.<Object>singular(COMPANY).through(RelationPath.<Object>collection(TAGS));

        assertThat(chained.segment()).isEqualTo("company.tags");
        assertThat(chained.cardinality()).isEqualTo(RelationPath.Cardinality.COLLECTION);
    }

    @Test
    void shouldChainEmbeddableViaThrough() {

        final EmbeddablePath<Object> chained
            = RelationPath.<Object>singular(COMPANY).through(EmbeddablePath.<Object>of("address"));

        assertThat(chained.segment()).isEqualTo("company.address");
    }

    @Test
    void shouldBuildIsEmptyLeafForCollection() {

        final FilterPredicate predicate = RelationPath.<Object>collection(DEPARTMENTS).isEmpty();

        assertThat(predicate).isInstanceOf(FilterPredicate.Leaf.class);
        final FilterCriterion criterion = ((FilterPredicate.Leaf) predicate).criterion();
        assertThat(criterion.field()).isEqualTo(DEPARTMENTS);
        assertThat(criterion.operator()).isEqualTo(Operator.IS_EMPTY);
    }

    @Test
    void shouldBuildContainsValueLeafForCollection() {

        final FilterPredicate predicate = RelationPath.<Object>collection(TAGS).containsValue(PREMIUM);

        assertThat(predicate).isInstanceOf(FilterPredicate.Leaf.class);
        final FilterCriterion criterion = ((FilterPredicate.Leaf) predicate).criterion();
        assertThat(criterion.field()).isEqualTo(TAGS);
        assertThat(criterion.operator()).isEqualTo(Operator.MEMBER_OF);
        assertThat(criterion.values()).containsExactly(PREMIUM);
    }

    @Test
    void shouldRejectCollectionOpOnSingularRelationship() {

        final RelationPath<Object> singular = RelationPath.singular(COMPANY);

        assertThatThrownBy(singular::isEmpty).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("singular");
    }
}

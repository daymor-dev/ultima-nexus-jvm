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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link KmpAggregateOperation}, read through the multiplatform client it is rendered into.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KmpAggregateOperationTest {

    /** The signature opening the generated operation. */
    private static final String SIGNATURE = "public suspend fun aggregate(";

    /** The projection parameter of an entity that names no aggregable field. */
    private static final String COUNT_ONLY = "projections: List<KmpAggregateProjection<Nothing>>,";

    /** The paged-list operation. */
    private static final String FIND_ALL = "FIND_ALL";

    @Test
    void shouldTypeTheProjectionsAndGroupByWithTheEntityVocabulary() {

        final String source = client(AggregateFixtures.play(), AggregateFixtures.aggregated());

        assertThat(operation(source)).as("the request can only name the server's allowlisted fields")
            .contains("projections: List<KmpAggregateProjection<PlayAggregateField>>,")
            .contains("groupBy: List<PlayGroupField> = emptyList(),")
            .as("and filters like the paged list")
            .contains("trackEq: String? = null,")
            .contains("): List<KmpAggregateRow> {");
    }

    @Test
    void shouldSendTheCheckedQueryWithTheFiltersToTheAggregateRoute() {

        final String operation = operation(client(AggregateFixtures.play(), AggregateFixtures.aggregated()));

        assertThat(operation).contains("val query = KmpAggregateQuery(projections, groupBy)")
            .contains("method = KmpHttpMethod.GET,")
            .contains("pathTemplate = \"/plays/aggregate\",")
            .contains("queryParameters = query.parameters + listOfNotNull(trackEq?.let { \"trackEq\" to it })")
            .contains("return transport.sendForAggregate(request, query)");
    }

    @Test
    void shouldDocumentThatTheOperationIsNetworkOnly() {

        assertThat(client(AggregateFixtures.play(), AggregateFixtures.aggregated()))
            .contains("Network only: the server computes the answer when called and nothing is cached or queued,")
            .contains("whose failure is OFFLINE.");
    }

    @Test
    void shouldImportTheAggregateRuntimeOnlyWhenTheOperationIsGenerated() {

        final String aggregated = client(AggregateFixtures.play(), AggregateFixtures.aggregated());
        final String plain = client(AggregateFixtures.play(CrudOperationSet.of(FIND_ALL)), QueryConfig.disabled());

        assertThat(aggregated).contains("import dev.daymor.ultimanexus.kmp.client.KmpAggregateProjection\n")
            .contains("import dev.daymor.ultimanexus.kmp.client.KmpAggregateQuery\n")
            .contains("import dev.daymor.ultimanexus.kmp.client.KmpAggregateRow\n")
            .contains("import dev.daymor.ultimanexus.kmp.client.sendForAggregate\n");
        assertThat(plain).as("an entity the server aggregates nothing for gets no operation and no import")
            .doesNotContain(SIGNATURE)
            .doesNotContain("KmpAggregate")
            .doesNotContain("sendForAggregate");
    }

    @Test
    void shouldOfferTheRowCountAloneWhenTheEntityNamesNoField() {

        final String operation = operation(
            client(AggregateFixtures.play(CrudOperationSet.all()), AggregateFixtures.aggregated(Set.of(), Set.of())));

        assertThat(operation).as("Nothing admits only the field-less count()")
            .contains(COUNT_ONLY)
            .as("a request with nothing to group by takes no group-by")
            .doesNotContain("groupBy")
            .contains("val query = KmpAggregateQuery(projections)");
    }

    @Test
    void shouldServeTheAggregateTheOperationSetAloneDeclares() {

        final String operation
            = operation(client(AggregateFixtures.play(CrudOperationSet.all()), QueryConfig.disabled()));

        assertThat(operation).contains(COUNT_ONLY)
            .contains("or: Boolean? = null,")
            .contains("queryParameters = query.parameters + listOfNotNull(or?.let { \"or\" to it.toString() })");
    }

    @Test
    void shouldBalanceEveryBraceOfTheClient() {

        final String source = client(AggregateFixtures.play(), AggregateFixtures.aggregated());

        assertThat(source.chars().filter(character -> character == '{').count())
            .isEqualTo(source.chars().filter(character -> character == '}').count());
    }

    private static String client(final EntityMetadata metadata, final QueryConfig queryConfig) {

        return new KmpClientGenerator(metadata, AggregateFixtures.PLAYS, "", queryConfig, ProjectionConfig.disabled(),
            ClientCapabilities.none()).generate();
    }

    private static String operation(final String source) {

        final int start = source.indexOf(SIGNATURE);

        assertThat(start).as("the client declares the aggregate operation").isNotNegative();
        return source.substring(start, source.indexOf("\n    }\n", start));
    }
}

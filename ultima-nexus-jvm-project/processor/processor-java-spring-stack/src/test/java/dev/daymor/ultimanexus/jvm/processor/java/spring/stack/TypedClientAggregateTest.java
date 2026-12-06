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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the {@code aggregate} method {@link ClientAggregateMethod} adds to the typed Java client.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TypedClientAggregateTest {

    @Test
    void shouldTakeTheAllowlistedAggregateRecordAndTheFilterRecord() {

        final String code = client(AggregateFixtures.play(), AggregateFixtures.aggregated());

        assertThat(code).contains("public List<Map<String, Object>> aggregate(final PlayAggregateRequest aggregate,")
            .contains("final PlayFilterRequest filter)");
    }

    @Test
    void shouldSendTheProjectionsGroupsAndFiltersToTheAggregateRoute() {

        final String code = client(AggregateFixtures.play(), AggregateFixtures.aggregated());

        assertThat(code).contains("\"/plays/aggregate\"")
            .contains(".queryParameters(\"aggregate\", aggregate.aggregate())")
            .contains(".queryParameters(\"groupBy\", aggregate.groupBy())")
            .contains(".queryParameter(\"trackEq\", filter.trackEq())")
            .contains(".responseType(List.class).elementType(Map.class)");
    }

    @Test
    void shouldOmitTheMethodWhenTheServerServesNoAggregate() {

        assertThat(client(AggregateFixtures.play(CrudOperationSet.of("FIND_ALL")), QueryConfig.disabled()))
            .doesNotContain(" aggregate(");
    }

    private static String client(final EntityMetadata metadata, final QueryConfig queryConfig) {

        return new TypedClientGenerator(metadata, "test.Processor", AggregateFixtures.PLAYS, "", queryConfig,
            ProjectionConfig.disabled(), ClientCapabilities.none()).generate().toString();
    }
}

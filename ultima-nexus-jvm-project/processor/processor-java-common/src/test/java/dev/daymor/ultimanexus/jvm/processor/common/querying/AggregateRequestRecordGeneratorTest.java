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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link AggregateRequestRecordGenerator} verifying
 * the typed {@code {Entity}AggregateRequest} record emission shape.
 *
 * <p>
 * The generator emits a record with two nullable list components
 * ({@code aggregate}, {@code groupBy}), private static
 * {@code AGGREGATABLE_FIELDS} and {@code GROUPABLE_FIELDS}
 * allowlists, and a {@code toAggregateRequest()} method delegating
 * to {@code AggregateValidation}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AggregateRequestRecordGeneratorTest {

    /** Sample package the entity lives in. */
    private static final String PACKAGE = "com.example.company";

    /** Sample entity simple name. */
    private static final String ENTITY = "Company";

    /** Canonical processor name. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** Aggregate-enabled flag. */
    private static final boolean AGGREGATE_ENABLED = true;

    /** Filter-enabled flag (off — aggregate is independent). */
    private static final boolean FILTER_DISABLED = false;

    /** Count-enabled flag (off — aggregate is independent). */
    private static final boolean COUNT_DISABLED = false;

    @Test
    void shouldThrowWhenAggregateDisabled() {

        final AggregateRequestRecordGenerator gen
            = new AggregateRequestRecordGenerator(QueryConfig.disabled(), PROCESSOR_NAME);

        assertThatThrownBy(gen::renderSource).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldThrowWhenConfigEnabledButAggregateFlagOff() {

        final QueryConfig filterOnlyConfig = QueryConfig.of(PACKAGE, ENTITY, List.of());
        final AggregateRequestRecordGenerator gen
            = new AggregateRequestRecordGenerator(filterOnlyConfig, PROCESSOR_NAME);

        assertThatThrownBy(gen::renderSource).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldEmitTypedRecordImplementingTypedAggregateRequest() {

        final QueryConfig config = aggregateConfig(Set.of(), Set.of());

        final String code = new AggregateRequestRecordGenerator(config, PROCESSOR_NAME).renderSource();

        assertThat(code).contains("public record CompanyAggregateRequest");
        assertThat(code).contains("implements TypedAggregateRequest {");
        assertThat(code).contains("@Generated");
        assertThat(code).contains("@Nullable List<String> aggregate");
        assertThat(code).contains("@Nullable List<String> groupBy");
    }

    @Test
    void shouldEmitToAggregateRequestDelegatingToValidation() {

        final QueryConfig config = aggregateConfig(Set.of(), Set.of());

        final String code = new AggregateRequestRecordGenerator(config, PROCESSOR_NAME).renderSource();

        assertThat(code).contains("public AggregateRequest toAggregateRequest()");
        assertThat(code).contains("AggregateValidation.validate(aggregate, AGGREGATABLE_FIELDS)");
        assertThat(code).contains("AggregateValidation.validateGroupBy(groupBy, GROUPABLE_FIELDS)");
        assertThat(code).contains("AggregateValidation.toAggregateRequest(projections, groupByPaths)");
    }

    @Test
    void shouldEmitEmptyAllowlistConstantsWhenNoPropertiesAggregableOrGroupable() {

        final QueryConfig config = aggregateConfig(Set.of(), Set.of());

        final String code = new AggregateRequestRecordGenerator(config, PROCESSOR_NAME).renderSource();

        assertThat(code).contains("private static final Set<String> AGGREGATABLE_FIELDS = Set.of();");
        assertThat(code).contains("private static final Set<String> GROUPABLE_FIELDS = Set.of();");
    }

    @Test
    void shouldEmitAllowlistConstantsCarryingDeclaredFields() {

        final QueryConfig config = aggregateConfig(Set.of("revenue", "employeeCount"), Set.of("status"));

        final String code = new AggregateRequestRecordGenerator(config, PROCESSOR_NAME).renderSource();

        assertThat(code).contains(
            "private static final Set<String> AGGREGATABLE_FIELDS = Set.of(\"employeeCount\"," + " \"revenue\");");
        assertThat(code).contains("private static final Set<String> GROUPABLE_FIELDS = Set.of(\"status\");");
    }

    @Test
    void shouldImportAggregateContractTypesFromFilterPackage() {

        final QueryConfig config = aggregateConfig(Set.of(), Set.of());

        final String code = new AggregateRequestRecordGenerator(config, PROCESSOR_NAME).renderSource();

        assertThat(code).contains("import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateProjection;");
        assertThat(code).contains("import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;");
        assertThat(code).contains("import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateValidation;");
        assertThat(code)
            .contains("import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedAggregateRequest;");
        assertThat(code).doesNotContain("import com.example.company.CompanyEntity;");
    }

    private static QueryConfig aggregateConfig(final Set<String> aggregable, final Set<String> groupable) {

        return new QueryConfig(PACKAGE, ENTITY, List.of(), List.of(), List.of(), FILTER_DISABLED, COUNT_DISABLED,
            AGGREGATE_ENABLED, aggregable, groupable, false, false, false);
    }
}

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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.QuerySurfaces;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

/**
 * Chooses the per-operator suites of the filterable matrix from the operators the chosen filter field exposes and
 * from whether the stack serves a standalone count.
 *
 * <p>
 * A field may be curated to a narrower operator set than its type default (for example
 * {@code @Filter(operators = {EQ, STARTS_WITH})}); a test for an operator the controller does not bind would pass
 * on an ignored query parameter. Each operator is therefore its own suite, mixed in only when the field exposes
 * it, and so is the count surface, which the stack serves whenever the entity counts, by declaration or by
 * operation.
 * </p>
 *
 * {@snippet :
 *
 * List<ClassName> suites = FilterableSuiteGates.interfaces(metadata, flags, queryConfig);
 * }
 *
 * @author Malcolm Rozé
 * @see    FilterableAccessMethods
 * @since  0.9.0
 */
final class FilterableSuiteGates {

    private FilterableSuiteGates() {

        // Not instantiable
    }

    /**
     * The operator and count suites that apply to the entity, in declaration order.
     *
     * @param  metadata    the entity metadata
     * @param  flags       the resolved surface flags
     * @param  queryConfig the resolved query block
     * @return             the suites to mix in beside the exact-match suite; empty when that suite does not apply
     */
    static List<ClassName> interfaces(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final QueryConfig queryConfig) {

        final List<ClassName> suites = new ArrayList<>();

        if (!FilterableAccessMethods.applies(metadata, flags, queryConfig)) {

            return suites;
        }
        final FilterableAccessMethods.FilterFieldPlan plan = FilterableAccessMethods.resolvePlan(metadata, queryConfig);

        if (plan == null) {

            return suites;
        }
        addIf(suites, plan.hasNeq(), FtFactSuiteNames.FILTERABLE_NEQ);
        addIf(suites, plan.hasStartsWith(), FtFactSuiteNames.FILTERABLE_STARTS_WITH);
        addIf(suites, plan.hasIn(), FtFactSuiteNames.FILTERABLE_IN);
        addIf(suites, plan.hasCaseInsensitiveContains(), FtFactSuiteNames.FILTERABLE_CASE_INSENSITIVE);
        addIf(suites, plan.hasNotContains(), FtFactSuiteNames.FILTERABLE_NOT_CONTAINS);
        addIf(suites, QuerySurfaces.of(metadata, queryConfig).counted(), FtFactSuiteNames.FILTERABLE_COUNT);
        return suites;
    }

    private static void addIf(final List<ClassName> sink, final boolean condition, final ClassName suite) {

        if (condition) {

            sink.add(suite);
        }
    }
}

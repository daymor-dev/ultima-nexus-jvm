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

package dev.daymor.ultimanexus.jvm.processor.java.spring.action;

import com.squareup.javapoet.ClassName;

/**
 * Constant pool of {@link ClassName} references for the reactive
 * business-action runtime types the reactive action generators emit.
 *
 * <p>
 * The peer of {@link ActionClassNames} for the reactive stack: the reactive
 * action input ports, the filtered-write runner a bulk action runs through,
 * and the bulk limits it is bounded by.
 * </p>
 *
 * {@snippet :
 * builder.addSuperinterface(
 *     ParameterizedTypeName.get(ReactiveActionClassNames.INPUT_PORT_STATIC_QUERY_ACTION, commandType, resultType));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.DataClass")
public final class ReactiveActionClassNames {

    /** Reactive input-port package. */
    private static final String INPUT_PORT_REACTIVE = "dev.daymor.ultimanexus.jvm.application.port.input.reactive";

    /** Reactive output-port package. */
    private static final String OUTPUT_PORT_REACTIVE = "dev.daymor.ultimanexus.jvm.application.port.output.reactive";

    /** Webflux service package — home of the filtered-write runner. */
    private static final String WEBFLUX_SERVICE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service";

    /** Annotation package — home of the bulk-safety policy. */
    private static final String ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation";

    /** Bulk-contract package. */
    private static final String CONTRACT_BULK = "dev.daymor.ultimanexus.jvm.application.contract.bulk";

    /** {@code ReactiveInputPortFactoryAction} — the reactive static-factory use-case base. */
    public static final ClassName INPUT_PORT_FACTORY_ACTION
        = ClassName.get(INPUT_PORT_REACTIVE, "ReactiveInputPortFactoryAction");

    /** {@code ReactiveInputPortStaticQueryAction} — the reactive static-query use-case base. */
    public static final ClassName INPUT_PORT_STATIC_QUERY_ACTION
        = ClassName.get(INPUT_PORT_REACTIVE, "ReactiveInputPortStaticQueryAction");

    /** {@code ReactiveInputPortBulkAction} — the reactive bulk-mutation use-case base. */
    public static final ClassName INPUT_PORT_BULK_ACTION
        = ClassName.get(INPUT_PORT_REACTIVE, "ReactiveInputPortBulkAction");

    /** {@code ReactiveOutputPortFindAllFiltered} — the port a bulk action finds its rows through. */
    public static final ClassName OUTPUT_PORT_FIND_ALL_FILTERED
        = ClassName.get(OUTPUT_PORT_REACTIVE, "ReactiveOutputPortFindAllFiltered");

    /** {@code ReactiveFilteredWrites} — runs a bulk action's find-and-write series in one bounded transaction. */
    public static final ClassName FILTERED_WRITES = ClassName.get(WEBFLUX_SERVICE, "ReactiveFilteredWrites");

    /** {@code BulkLimits} — the bounds a bulk action's series runs under. */
    public static final ClassName BULK_LIMITS = ClassName.get(CONTRACT_BULK, "BulkLimits");

    /** {@code BulkSafety} — the filter-required policy, switched off for an action's own filter. */
    public static final ClassName BULK_SAFETY = ClassName.get(ANNOTATION, "BulkSafety");

    private ReactiveActionClassNames() {

        // Not instantiable
    }
}

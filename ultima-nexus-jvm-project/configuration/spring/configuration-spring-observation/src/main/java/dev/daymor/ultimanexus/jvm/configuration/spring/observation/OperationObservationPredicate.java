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

package dev.daymor.ultimanexus.jvm.configuration.spring.observation;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationPredicate;

/**
 * Micrometer {@link ObservationPredicate} that records a framework
 * CRUD observation only when its {@code operation} tag is in a
 * configured allow-list.
 *
 * <p>
 * Driven by {@code ultima-nexus.observability.operations}. When the
 * list is empty (the default) every operation is observed; otherwise
 * only the named operations are. The names are the {@code operation}
 * tag values the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.observation.FrameworkObservationConvention}
 * attaches — the service method names such as {@code save},
 * {@code findById}, {@code deleteById}, {@code findAll},
 * {@code count}, {@code saveAll}, ... — so any generated operation,
 * including the filtered and bulk surfaces, can be selected without
 * recompiling.
 * </p>
 *
 * <p>
 * Observations that carry no {@code operation} tag (anything not
 * produced by the framework convention) are left untouched — this
 * predicate only ever narrows the framework's own CRUD observations.
 * </p>
 *
 * {@snippet :
 *
 * // ultima-nexus.observability.operations = save, deleteById
 * ObservationPredicate predicate = new OperationObservationPredicate(List.of("save", "deleteById"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class OperationObservationPredicate implements ObservationPredicate {

    /** The {@code operation} low-cardinality tag key. */
    private static final String OPERATION_TAG = "operation";

    /** The allow-listed operation names; empty means observe everything. */
    private final Set<String> allowedOperations;

    /**
     * Creates the predicate from the configured operation names.
     *
     * {@snippet :
     *
     * ObservationPredicate predicate = new OperationObservationPredicate(List.of("save", "deleteById"));
     * }
     *
     * @param operations the operation names to observe; empty to
     *                   observe every operation.
     */
    public OperationObservationPredicate(final List<String> operations) {

        this.allowedOperations = new LinkedHashSet<>(operations);
    }

    @Override
    public boolean test(final String name, final Observation.Context context) {

        if (allowedOperations.isEmpty()) {

            return true;
        }
        final KeyValue operation = context.getLowCardinalityKeyValue(OPERATION_TAG);

        return operation == null || allowedOperations.contains(operation.getValue());
    }
}

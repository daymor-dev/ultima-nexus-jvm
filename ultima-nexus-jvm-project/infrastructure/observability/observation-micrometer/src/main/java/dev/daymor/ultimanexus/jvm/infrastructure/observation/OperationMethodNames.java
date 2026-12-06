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

package dev.daymor.ultimanexus.jvm.infrastructure.observation;

import java.util.Map;

import dev.daymor.ultimanexus.jvm.annotation.LoggedOperation;

/**
 * Maps {@link LoggedOperation} enum constants to the generated method
 * names the framework's observation convention emits as the
 * {@code operation} tag value.
 *
 * <p>
 * Used by {@link FrameworkObservationConvention} to decide whether a
 * given observation falls inside the entity's
 * {@code @Logged(operations = ...)} allow-list at runtime.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    LoggedOperation
 * @since  0.9.0
 */
final class OperationMethodNames {

    /** Maps every {@link LoggedOperation} to the generated method name. */
    private static final Map<LoggedOperation, String> METHODS = Map.ofEntries(Map.entry(LoggedOperation.SAVE, "save"),
        Map.entry(LoggedOperation.FIND_BY_ID, "findById"), Map.entry(LoggedOperation.FIND_ALL, "findAll"),
        Map.entry(LoggedOperation.COUNT, "count"), Map.entry(LoggedOperation.AGGREGATE, "aggregate"),
        Map.entry(LoggedOperation.EXISTS_BY_ID, "existsById"), Map.entry(LoggedOperation.UPDATE_BY_ID, "updateById"),
        Map.entry(LoggedOperation.PATCH_BY_ID, "applyPatchById"), Map.entry(LoggedOperation.DELETE_BY_ID, "deleteById"),
        Map.entry(LoggedOperation.SAVE_ALL, "saveAll"), Map.entry(LoggedOperation.UPDATE_ALL, "updateAll"),
        Map.entry(LoggedOperation.PATCH_ALL, "patchAll"), Map.entry(LoggedOperation.DELETE_ALL_BY_ID, "deleteAllById"),
        Map.entry(LoggedOperation.UPDATE_FILTERED, "updateAllFiltered"),
        Map.entry(LoggedOperation.PATCH_FILTERED, "patchAllFiltered"),
        Map.entry(LoggedOperation.DELETE_FILTERED, "deleteAllFiltered"));

    private OperationMethodNames() {

        // Not instantiable
    }

    /**
     * Returns the generated method name corresponding to the given
     * {@link LoggedOperation} constant, or the constant's
     * {@link Enum#name() name} when no mapping exists (the operation
     * is forward-compatible with the runtime).
     *
     * @param  operation the operation constant.
     * @return           the matching method name.
     */
    static String methodFor(final LoggedOperation operation) {

        return METHODS.getOrDefault(operation, operation.name());
    }
}

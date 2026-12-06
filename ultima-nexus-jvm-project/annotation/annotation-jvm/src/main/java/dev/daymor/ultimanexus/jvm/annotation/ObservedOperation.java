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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * Enumerates every generated service operation that can be
 * individually observed, used to scope {@code @Observed} per entity
 * via {@link Observed#operations()}.
 *
 * <p>
 * This is the complete observable surface — the core CRUD reads and
 * writes plus the bulk and filtered-write operations. It is a
 * dedicated enum (rather than reusing {@link CrudOperation} or
 * {@link BulkOperation}) so a single
 * {@code @Observed(operations = ...)} list can name any operation
 * regardless of which feature annotation generated it. An empty
 * selection observes them all.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Bulk(operations = {
 *     BulkOperation.SAVE_ALL
 * })
 * @Observed(operations = {
 *     ObservedOperation.SAVE, ObservedOperation.SAVE_ALL
 * })
 * public record Company(@Nullable java.util.UUID id, String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Observed
 * @since  0.9.0
 */
public enum ObservedOperation {

    /**
     * Single find by identifier ({@code findById}).
     */
    FIND_BY_ID,

    /**
     * Existence check by identifier ({@code existsById}).
     */
    EXISTS_BY_ID,

    /**
     * Paginated / filtered list ({@code findAll}).
     */
    FIND_ALL,

    /**
     * Filtered count ({@code count}).
     */
    COUNT,

    /**
     * Filtered aggregate ({@code aggregate}).
     */
    AGGREGATE,

    /**
     * Single save ({@code save}).
     */
    SAVE,

    /**
     * Single update by identifier ({@code updateById}).
     */
    UPDATE_BY_ID,

    /**
     * Single patch by identifier ({@code applyPatchById}).
     */
    PATCH_BY_ID,

    /**
     * Single delete by identifier ({@code deleteById}).
     */
    DELETE_BY_ID,

    /**
     * Bulk save ({@code saveAll}).
     */
    SAVE_ALL,

    /**
     * Bulk update ({@code updateAll}).
     */
    UPDATE_ALL,

    /**
     * Bulk patch ({@code patchAll}).
     */
    PATCH_ALL,

    /**
     * Bulk delete by identifiers ({@code deleteAllById}).
     */
    DELETE_ALL_BY_ID,

    /**
     * Filtered bulk update ({@code updateAllFiltered}).
     */
    UPDATE_FILTERED,

    /**
     * Filtered bulk patch ({@code patchAllFiltered}).
     */
    PATCH_FILTERED,

    /**
     * Filtered bulk delete ({@code deleteAllFiltered}).
     */
    DELETE_FILTERED
}

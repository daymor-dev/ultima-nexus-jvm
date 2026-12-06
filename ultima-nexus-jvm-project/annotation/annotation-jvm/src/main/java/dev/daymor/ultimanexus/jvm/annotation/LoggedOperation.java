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
 * Enumerates the framework-generated CRUD operations a {@link Logged}
 * annotation can narrow logging to.
 *
 * <p>
 * Empty {@link Logged#operations()} (the default) emits log records
 * for every operation; listing constants restricts the handler to
 * just those. The same constant set maps 1:1 to the operation tag
 * value the framework's observation convention attaches, so a paired
 * {@code @Logged(operations = SAVE)} narrows logging to the same
 * operation Micrometer metrics + tracing record.
 * </p>
 *
 * {@snippet :
 *
 * @GenerateStack
 * @Logged(operations = {
 *     LoggedOperation.SAVE, LoggedOperation.DELETE_BY_ID
 * })
 * public record Company(@Nullable UUID id, String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Logged
 * @since  0.9.0
 */
public enum LoggedOperation {

    /** {@code save}. */
    SAVE,

    /** {@code findById}. */
    FIND_BY_ID,

    /** {@code findAll}. */
    FIND_ALL,

    /** {@code count}. */
    COUNT,

    /** {@code aggregate}. */
    AGGREGATE,

    /** {@code existsById}. */
    EXISTS_BY_ID,

    /** {@code updateById}. */
    UPDATE_BY_ID,

    /** {@code applyPatchById}. */
    PATCH_BY_ID,

    /** {@code deleteById}. */
    DELETE_BY_ID,

    /** {@code saveAll}. */
    SAVE_ALL,

    /** {@code updateAll}. */
    UPDATE_ALL,

    /** {@code patchAll}. */
    PATCH_ALL,

    /** {@code deleteAllById}. */
    DELETE_ALL_BY_ID,

    /** {@code updateAllFiltered}. */
    UPDATE_FILTERED,

    /** {@code patchAllFiltered}. */
    PATCH_FILTERED,

    /** {@code deleteAllFiltered}. */
    DELETE_FILTERED
}

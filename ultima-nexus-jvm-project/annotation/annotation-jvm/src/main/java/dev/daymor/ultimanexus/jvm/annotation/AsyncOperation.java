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
 * The operations that can be made asynchronous through {@link Async}.
 *
 * <p>
 * Only genuinely long-running, write-shaped operations are eligible. A
 * heavy persist with side effects (events, outbox, cascades) or a large
 * batch is the case where returning {@code 202 Accepted} now and letting
 * the caller poll a job beats holding the connection. Reads
 * ({@code findById}, {@code findAll}, {@code count}, {@code exists},
 * {@code aggregate}) are deliberately excluded: they are cheap on virtual
 * threads, and a {@code 202} for a read is an anti-pattern — the caller
 * wants the value now.
 * </p>
 *
 * {@snippet :
 * // Make the heavy bulk save and the single save asynchronous
 * @GenerateStack
 * @Async({
 *     AsyncOperation.SAVE_ALL, AsyncOperation.SAVE
 * })
 * public record Report(@Nullable UUID id, String title) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Async
 * @since  0.9.0
 */
public enum AsyncOperation {

    /**
     * Single-entity create/persist ({@code POST /}).
     */
    SAVE,

    /**
     * Single-entity full update ({@code PUT /{id}}).
     */
    UPDATE_BY_ID,

    /**
     * Single-entity partial update ({@code PATCH /{id}}).
     */
    PATCH_BY_ID,

    /**
     * Single-entity delete ({@code DELETE /{id}}).
     */
    DELETE_BY_ID,

    /**
     * Bulk create from a request body ({@code POST /bulk}).
     */
    SAVE_ALL,

    /**
     * Bulk full update from a request body.
     */
    UPDATE_ALL,

    /**
     * Bulk partial update from a request body.
     */
    PATCH_ALL,

    /**
     * Bulk delete by a list of identifiers.
     */
    DELETE_ALL_BY_ID,

    /**
     * Bulk delete of every row.
     */
    DELETE_ALL,

    /**
     * Predicate-driven mass full update.
     */
    UPDATE_FILTERED,

    /**
     * Predicate-driven mass partial update.
     */
    PATCH_FILTERED,

    /**
     * Predicate-driven mass delete.
     */
    DELETE_FILTERED
}

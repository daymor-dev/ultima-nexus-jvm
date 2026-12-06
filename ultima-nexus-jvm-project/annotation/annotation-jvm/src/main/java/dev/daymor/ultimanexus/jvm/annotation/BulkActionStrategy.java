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
 * How a {@linkplain Action#bulk() bulk} business action persists its
 * mutation across the filtered set.
 *
 * <p>
 * A bulk action runs a user's self-mutation method over every entity that
 * matches the request filter. There are two ways to write the result: load
 * each row and save it back (correct for any logic), or compile the change
 * into one set-based {@code UPDATE ... WHERE} (fast, but only valid when
 * the action is a uniform column assignment). This strategy chooses
 * between them.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Queryable(filterable = true)
 * public record Order(@Nullable UUID id, OrderStatus status) {
 *
 *     // Default AUTO -> iterative: correct for any per-row logic.
 *     @Action(bulk = true)
 *     public Order cancel() {
 *
 *         return new Order(id, OrderStatus.CANCELLED);
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    Action#bulkStrategy()
 * @since  0.9.0
 */
public enum BulkActionStrategy {

    /**
     * Let the framework choose. Resolves to the iterative strategy — the
     * one that is correct for any action — unless the framework can prove
     * the action reduces to a uniform column assignment, in which case it
     * may use the set-based strategy. This is the safe default: it never
     * trades correctness for speed.
     */
    AUTO,

    /**
     * Load every matching entity, apply the action method to each, and
     * save the results back. Correct for any action — branches, computed
     * values, per-row state — and honours optimistic locking, auditing,
     * and soft-delete per row. One write per matched row.
     */
    ITERATIVE,

    /**
     * Compile the action into a single set-based {@code UPDATE ... WHERE}
     * over the filtered set. Fast for large sets, but valid only when the
     * action is a uniform column assignment that does not depend on each
     * row's current state. Opt in explicitly when that is true.
     */
    SET_BASED
}

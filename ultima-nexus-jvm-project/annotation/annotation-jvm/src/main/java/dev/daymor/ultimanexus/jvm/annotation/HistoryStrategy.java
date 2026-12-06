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
 * How much of an audited entity each recorded revision keeps.
 *
 * <p>
 * The choice trades storage for reconstruction cost. {@link #SNAPSHOT}
 * records the entity's full state at every revision, so reading a past
 * version is a single row read; {@link #DIFF} records only the fields
 * that actually changed, so a wide entity edited one field at a time
 * costs far less, at the price of replaying the diffs to rebuild a full
 * past state.
 * </p>
 *
 * {@snippet :
 * // A wide entity edited a field at a time — record only what changed.
 * @GenerateStack
 * @History(strategy = HistoryStrategy.DIFF)
 * public record Contract(@Nullable UUID id, String reference, String terms) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    History
 * @since  0.9.0
 */
public enum HistoryStrategy {

    /**
     * Records the entity's complete state at each revision.
     *
     * <p>
     * The simplest and fastest to read back — a past version is the
     * revision's recorded state, with no replay — at the cost of
     * repeating unchanged fields on every revision.
     * </p>
     */
    SNAPSHOT,

    /**
     * Records only the fields whose value changed in the revision.
     *
     * <p>
     * Compact for wide entities with narrow edits, and it answers "what
     * changed in this revision" directly. Rebuilding a complete past
     * state means replaying the diffs from the creating revision forward.
     * </p>
     */
    DIFF
}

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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import org.springframework.data.relational.core.query.Criteria;

/**
 * Joins guards onto a caller's relational criteria so that no disjunction in
 * the caller's filter can reach past them.
 *
 * {@snippet :
 *
 * Criteria requested = RelationalCriteriaFactory.toCriteria(filter);
 *
 * Criteria positioned = RelationalConjunction.conjoin(requested, keyset);
 * // (a OR b) AND (keyset)
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalCriteriaFactory
 * @since  0.9.0
 */
public final class RelationalConjunction {

    private RelationalConjunction() {

        // Not instantiable
    }

    /**
     * Joins a guard to the caller's criteria as a conjunct of the whole of
     * them.
     *
     * <p>
     * {@link Criteria} builds a flat chain: {@code requested.and(guard)} renders
     * {@code a OR b AND guard}, and because {@code AND} binds tighter, every row
     * matching {@code a} escapes the guard. Nesting both sides is the only
     * composition that parenthesises them, so every guard a store adds to a
     * caller's filter — a keyset position, a row owner, a search match — goes
     * through here.
     * </p>
     *
     * {@snippet :
     *
     * Criteria requested = RelationalCriteriaFactory.toCriteria(filter);
     *
     * Criteria positioned = RelationalConjunction.conjoin(requested, keyset);
     * // (a OR b) AND (keyset)
     * }
     *
     * @param  requested the caller's criteria, possibly a disjunction.
     * @param  guard     the criteria every row must also satisfy.
     * @return           both, each parenthesised when both are present.
     */
    public static Criteria conjoin(final Criteria requested, final Criteria guard) {

        if (guard.isEmpty()) {

            return requested;
        }

        if (requested.isEmpty()) {

            return guard;
        }
        return Criteria.empty().and(requested).and(guard);
    }
}

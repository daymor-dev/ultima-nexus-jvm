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

package dev.daymor.ultimanexus.jvm.application.contract.filter.path;

import java.util.Arrays;
import java.util.List;

/**
 * Boolean combinators that compose {@link FilterPredicate} values
 * into trees.
 *
 * <p>
 * The combinators preserve the boolean structure passed by the
 * user — there is no automatic flattening of nested
 * conjunctions / disjunctions. Persistence adapters render the
 * tree exactly as composed; this lets callers control predicate
 * grouping precisely without the flattener fighting them.
 * </p>
 *
 * {@snippet :
 *
 * FilterPredicate p = FilterPredicates.or(CompanyPaths.NAME.eq("Acme"),
 *     FilterPredicates.and(CompanyPaths.STATUS.eq("ACTIVE"), CompanyPaths.SIZE.gt(100)));
 * }
 *
 * @author Malcolm Rozé
 * @see    FilterPredicate
 * @since  0.9.0
 */
public final class FilterPredicates {

    private FilterPredicates() {

        // Not instantiable
    }

    /**
     * Combines the given predicates with logical conjunction.
     *
     * @param  predicates the children to AND together; at least
     *                    one is required.
     * @return            the composed predicate.
     */
    public static FilterPredicate and(final FilterPredicate... predicates) {

        return new FilterPredicate.Composite(FilterPredicate.BooleanOp.AND, Arrays.asList(predicates));
    }

    /**
     * Combines the given predicates with logical conjunction.
     *
     * @param  predicates the children to AND together; at least
     *                    one is required.
     * @return            the composed predicate.
     */
    public static FilterPredicate and(final List<FilterPredicate> predicates) {

        return new FilterPredicate.Composite(FilterPredicate.BooleanOp.AND, predicates);
    }

    /**
     * Combines the given predicates with logical disjunction.
     *
     * @param  predicates the children to OR together; at least
     *                    one is required.
     * @return            the composed predicate.
     */
    public static FilterPredicate or(final FilterPredicate... predicates) {

        return new FilterPredicate.Composite(FilterPredicate.BooleanOp.OR, Arrays.asList(predicates));
    }

    /**
     * Combines the given predicates with logical disjunction.
     *
     * @param  predicates the children to OR together; at least
     *                    one is required.
     * @return            the composed predicate.
     */
    public static FilterPredicate or(final List<FilterPredicate> predicates) {

        return new FilterPredicate.Composite(FilterPredicate.BooleanOp.OR, predicates);
    }

    /**
     * Negates the given predicate.
     *
     * @param  predicate the predicate to negate.
     * @return           the composed predicate.
     */
    public static FilterPredicate not(final FilterPredicate predicate) {

        return new FilterPredicate.Composite(FilterPredicate.BooleanOp.NOT, List.of(predicate));
    }
}

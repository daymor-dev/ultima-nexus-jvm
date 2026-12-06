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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;

/**
 * A vendor-neutral predicate tree built by the type-safe path DSL
 * ({@link ScalarPath}, {@link RelationPath}, {@link EmbeddablePath})
 * and the {@link FilterPredicates} combinators.
 *
 * <p>
 * A {@code FilterPredicate} is either a leaf wrapping a single
 * {@link FilterCriterion} (a {@code (path, operator, values)} triple)
 * or a composite combining one or more children with a boolean
 * operator. Persistence adapters walk the tree to compile the
 * native predicate; the contract module carries no persistence
 * dependency and never inspects the tree itself.
 * </p>
 *
 * <p>
 * The DSL produces these values; user code seldom constructs them
 * by hand. To build a custom predicate from generated paths:
 * </p>
 *
 * {@snippet :
 *
 * FilterPredicate p = FilterPredicates.and(CompanyPaths.NAME.eq("Acme"),
 *     FilterPredicates.or(CompanyPaths.STATUS.eq("ACTIVE"), CompanyPaths.STATUS.eq("PENDING")));
 * }
 *
 * @author Malcolm Rozé
 * @see    ScalarPath
 * @see    RelationPath
 * @see    EmbeddablePath
 * @see    FilterPredicates
 * @since  0.9.0
 */
public sealed interface FilterPredicate {

    /**
     * A predicate-tree leaf wrapping a single
     * {@link FilterCriterion}.
     *
     * @param  criterion the criterion this leaf wraps; never
     *                   {@code null}.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    record Leaf(FilterCriterion criterion) implements FilterPredicate {

        /**
         * Canonical constructor performing null validation.
         *
         * @param criterion the criterion this leaf wraps; never
         *                  {@code null}.
         */
        public Leaf {

            Objects.requireNonNull(criterion, "criterion");
        }
    }

    /**
     * A predicate-tree composite combining one or more children
     * with a boolean operator.
     *
     * <p>
     * The {@link BooleanOp#NOT} composite has exactly one child;
     * the {@link BooleanOp#AND} and {@link BooleanOp#OR} composites
     * have one or more children. The constructor enforces these
     * arities.
     * </p>
     *
     * @param  op       the boolean operator combining the children.
     * @param  children the predicate children; defensively copied,
     *                  must contain no {@code null} entries.
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    record Composite(BooleanOp op, List<FilterPredicate> children) implements FilterPredicate {

        /**
         * Canonical constructor performing null and arity
         * validation and defensively copying {@code children}.
         *
         * @param op       the boolean operator combining the
         *                 children.
         * @param children the predicate children; defensively
         *                 copied, must contain no {@code null}
         *                 entries.
         */
        public Composite {

            Objects.requireNonNull(op, "op");
            Objects.requireNonNull(children, "children");
            children = Collections.unmodifiableList(new ArrayList<>(children));

            if (children.isEmpty()) {

                throw new IllegalArgumentException(op + " composite requires at least one child predicate");
            }

            if (children.contains(null)) {

                throw new IllegalArgumentException(op + " composite must not contain null children");
            }

            if (op == BooleanOp.NOT && children.size() != 1) {

                throw new IllegalArgumentException("NOT composite requires exactly one child, got " + children.size());
            }
        }
    }

    /**
     * The boolean operator combining a {@link Composite}'s
     * children.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    enum BooleanOp {

        /** Logical conjunction — all children must match. */
        AND,

        /** Logical disjunction — at least one child must match. */
        OR,

        /** Logical negation — the single child must not match. */
        NOT
    }
}

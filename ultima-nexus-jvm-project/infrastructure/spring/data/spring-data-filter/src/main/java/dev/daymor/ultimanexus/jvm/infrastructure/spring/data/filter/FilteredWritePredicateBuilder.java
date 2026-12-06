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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import jakarta.persistence.criteria.CommonAbstractCriteria;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Renders a framework {@link FilterRequest} to a single JPA
 * {@link Predicate} suitable for the {@code WHERE} clause of a
 * {@code CriteriaUpdate} / {@code CriteriaDelete} statement.
 *
 * <p>
 * Each {@link FilterCriterion} is translated by the same
 * {@link CriterionPredicateFactory#render(FilterCriterion, Root, CommonAbstractCriteria, CriteriaBuilder, InverseRelationshipRegistry)}
 * method the read-side {@code count} / {@code aggregate} chains
 * use, then the per-criterion predicates are conjoined (or
 * disjoined, when {@link FilterRequest#combineWithOr()}). The
 * single-statement write path supports only scalar-path criteria
 * — a criterion whose dotted path crosses a plural attribute or
 * names an inverse relationship would need a correlated subquery,
 * which a {@code CriteriaUpdate} / {@code CriteriaDelete} cannot
 * portably host; such a criterion is rejected with an
 * {@link InvalidInputException} so the web layer maps it to an
 * HTTP 400 ("filtered writes only accept scalar-path predicates;
 * use the body-driven bulk endpoints for collection-driven
 * writes").
 * </p>
 *
 * <p>
 * The class is stateless and thread-safe.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    CriterionPredicateFactory
 * @since  0.9.0
 */
public final class FilteredWritePredicateBuilder {

    private FilteredWritePredicateBuilder() {

        // Not instantiable
    }

    /**
     * Renders the given filter request to a single conjunction (or
     * disjunction) {@link Predicate} rooted at {@code root}, or
     * {@code null} when the request carries no criteria.
     *
     * @param  filter  the filter request; never {@code null}.
     * @param  root    the {@code CriteriaUpdate} / {@code CriteriaDelete}
     *                 root.
     * @param  builder the JPA criteria builder.
     * @return         the rendered predicate, or {@code null} when
     *                 {@code filter} is empty (matches every row).
     */
    public static @Nullable
        Predicate build(final FilterRequest filter, final Root<?> root, final CriteriaBuilder builder) {

        Objects.requireNonNull(filter, "filter");
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(builder, "builder");

        if (filter.isEmpty()) {

            return null;
        }
        final List<FilterCriterion> criteria = filter.criteria();
        final List<Predicate> predicates = new ArrayList<>(criteria.size());

        for (final FilterCriterion criterion: criteria) {

            predicates.add(renderCriterion(criterion, root, builder));
        }

        if (filter.combineWithOr()) {

            return builder.or(predicates);
        }
        return builder.and(predicates);
    }

    private static
        Predicate renderCriterion(final FilterCriterion criterion, final Root<?> root, final CriteriaBuilder builder) {

        try {

            return CriterionPredicateFactory.render(criterion, root, builder);
        } catch (final IllegalArgumentException | IllegalStateException ex) {

            throw new InvalidInputException("Invalid filter criterion '"
                + criterion.field()
                + "' for a predicate-driven write (operator "
                + criterion.operator()
                + "): "
                + ex.getMessage(), ex);
        }
    }
}

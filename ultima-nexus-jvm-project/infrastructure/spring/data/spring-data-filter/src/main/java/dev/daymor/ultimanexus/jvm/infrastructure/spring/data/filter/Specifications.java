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

import org.springframework.data.jpa.domain.Specification;

import dev.daymor.ultimanexus.jvm.application.contract.filter.path.FilterPredicate;
import dev.daymor.ultimanexus.jvm.application.contract.filter.path.FilterPredicates;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Bridges the vendor-neutral
 * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.path
 * filter-path DSL} into Spring Data JPA
 * {@link Specification} values.
 *
 * <p>
 * {@link #from} walks a {@link FilterPredicate} tree, rendering
 * each leaf via {@link CriterionPredicateFactory#render} (the same
 * canonical renderer the wire-form surface uses) and combining
 * composites with {@code cb.and(...)} / {@code cb.or(...)} /
 * {@code cb.not(...)}. Path-based predicates that cross a
 * {@code *ToMany} boundary are compiled to correlated
 * {@code EXISTS} subqueries by {@code CriterionPredicateFactory}
 * itself — the bridge does not re-implement that translation.
 * </p>
 *
 * <p>
 * Use this bridge inside a
 * {@code @Bean Specification<{Entity}Entity> {entity}CustomSpec()}
 * to layer programmatic predicates on top of the request-driven
 * filter without falling back to hand-written JPA Criteria.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * Specification<DepartmentEntity> departmentCustomSpec() {
 *
 *     return Specifications.from(DepartmentPaths.COMPANY.through(CompanyPaths.NAME).startsWith("Acme"));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FilterPredicate
 * @see    FilterPredicates
 * @see    CriterionPredicateFactory
 * @since  0.9.0
 */
public final class Specifications {

    private Specifications() {

        // Not instantiable
    }

    /**
     * Translates the given {@link FilterPredicate} tree into a
     * Spring Data JPA {@link Specification}.
     *
     * <p>
     * The returned specification is invoked once per
     * {@code findAll(spec, pageable)} call. Each leaf in the
     * predicate tree renders via
     * {@link CriterionPredicateFactory#render} so collection-boundary
     * paths produce {@code EXISTS} subqueries automatically.
     * </p>
     *
     * @param  predicate the predicate tree to translate; never
     *                   {@code null}.
     * @param  <E>       the entity type the specification is bound
     *                   to.
     * @return           a specification rendering the predicate
     *                   tree; never {@code null}.
     */
    public static <E> Specification<E> from(final FilterPredicate predicate) {

        Objects.requireNonNull(predicate, "predicate");
        return (root, query, builder) -> renderTree(predicate, root, query, builder);
    }

    private static Predicate renderTree(
        final FilterPredicate predicate, final Root<?> root, final CommonAbstractCriteria query,
        final CriteriaBuilder builder) {

        return switch (predicate) {

            case FilterPredicate.Leaf leaf -> renderLeaf(leaf, root, query, builder);
            case FilterPredicate.Composite composite -> renderComposite(composite, root, query, builder);
        };
    }

    private static Predicate renderLeaf(
        final FilterPredicate.Leaf leaf, final Root<?> root, final CommonAbstractCriteria query,
        final CriteriaBuilder builder) {

        try {

            return CriterionPredicateFactory.render(leaf.criterion(), root, query, builder);
        } catch (final IllegalArgumentException ex) {

            throw new InvalidInputException("Invalid filter predicate '"
                + leaf.criterion().field()
                + "' (operator "
                + leaf.criterion().operator()
                + "): "
                + ex.getMessage(), ex);
        }
    }

    private static Predicate renderComposite(
        final FilterPredicate.Composite composite, final Root<?> root, final CommonAbstractCriteria query,
        final CriteriaBuilder builder) {

        final List<Predicate> rendered = new ArrayList<>(composite.children().size());

        for (final FilterPredicate child: composite.children()) {

            rendered.add(renderTree(child, root, query, builder));
        }
        final Predicate[] array = rendered.toArray(new Predicate[0]);

        return switch (composite.op()) {

            case AND -> builder.and(array);
            case OR -> builder.or(array);
            case NOT -> builder.not(array[0]);
        };
    }
}

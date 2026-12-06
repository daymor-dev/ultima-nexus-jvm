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
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Direction;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Translates a framework
 * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest}
 * into a Spring Data JPA {@link Specification}, optionally
 * composed with a hand-rolled custom specification.
 *
 * <p>
 * Each {@link FilterCriterion} is rendered to a JPA Criteria
 * {@link Predicate} by
 * {@link CriterionPredicateFactory#render(FilterCriterion, Root, CriteriaBuilder)}
 * and combined by logical conjunction. When a non-null custom
 * {@link Specification} is supplied, the generated specification
 * is composed with it via {@link Specification#and(Specification)},
 * letting the caller layer hand-rolled predicates (tenant
 * scoping, soft-delete filters, contextual access checks) on
 * top of the request-driven filter without having to express them
 * as {@link FilterCriterion} values.
 * </p>
 *
 * <p>
 * If the renderer rejects a criterion's value (wrong type,
 * missing arity, malformed pattern), the resulting
 * {@link IllegalArgumentException} is wrapped in
 * {@link InvalidInputException} so the web layer can map it to
 * an HTTP 400 response with a structured problem detail.
 * </p>
 *
 * <p>
 * The class is stateless and thread-safe; one instance is enough
 * for the lifetime of the JVM. The boundary contract — which
 * fields are filterable, which operators are permitted on each —
 * is enforced structurally by the generated typed
 * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest}
 * record: only declared components can be bound from the wire,
 * so a runtime allowlist check is unnecessary.
 * </p>
 *
 * <p>
 * <strong>Type-name collision:</strong> framework {@code Order}
 * shares its simple name with {@link jakarta.persistence.criteria.Order}.
 * Because Java has no {@code import as}, the JPA type is imported
 * (it dominates Criteria-API call sites) and the framework
 * {@code Order} is referenced by fully-qualified name in the few
 * methods that need it.
 * </p>
 *
 * {@snippet :
 *
 * FilterSpecificationBuilder<Company> builder = new FilterSpecificationBuilder<>();
 *
 * Specification<Company> spec = builder.build(filterRequest, customSpec);
 *
 * Page<Company> page = repository.findAll(spec, pageable);
 * }
 *
 * @param  <E> The entity type the specification is bound to.
 * @author     Malcolm Rozé
 * @see        Specification
 * @see        CriterionPredicateFactory
 * @since      0.9.0
 */
@SuppressWarnings("PMD.CouplingBetweenObjects")
public final class FilterSpecificationBuilder<E> {

    /** The synthetic property path the filter exposes for the FTS column. */
    private static final String SEARCH_VECTOR_PATH = "searchVector";

    /** Argument name used by the {@code Objects.requireNonNull(filter, ...)} guard. */
    private static final String FILTER_ARG = "filter";

    /**
     * The inverse-relationship registry consulted by
     * {@link CriterionPredicateFactory} when rendering each
     * criterion. Default constructor uses
     * {@link InverseRelationshipRegistry#empty()}.
     */
    private final InverseRelationshipRegistry registry;

    /**
     * Constructs a builder with no inverse-relationship registry.
     *
     * <p>
     * Equivalent to
     * {@link #FilterSpecificationBuilder(InverseRelationshipRegistry)}
     * with {@link InverseRelationshipRegistry#empty()}; use when
     * the bound entity exposes no inverse-side filter paths.
     * </p>
     */
    public FilterSpecificationBuilder() {

        this(InverseRelationshipRegistry.empty());
    }

    /**
     * Constructs a builder with the supplied inverse-relationship
     * registry.
     *
     * <p>
     * Generated repositories pass their per-entity
     * {@code {Entity}InverseRegistry.INSTANCE} so criteria whose
     * first dotted-path segment names an inverse relationship
     * compile to {@code EXISTS} subqueries rooted at the
     * registered owning-side entity.
     * </p>
     *
     * @param registry the inverse-relationship registry; never
     *                 {@code null}.
     */
    public FilterSpecificationBuilder(final InverseRelationshipRegistry registry) {

        this.registry = Objects.requireNonNull(registry, "registry");
    }

    /**
     * Translates the given filter request into a JPA
     * {@link Specification}, optionally composed with a custom
     * specification.
     *
     * <p>
     * An empty request with no custom spec is translated to a
     * no-op specification (returning {@code null} from
     * {@link Specification#toPredicate(Root, CriteriaQuery, CriteriaBuilder)}),
     * which Spring Data interprets as "no predicate" — i.e. match
     * every row. An empty request with a custom spec returns the
     * custom spec unchanged.
     * </p>
     *
     * @param  filter the filter request to translate; never
     *                {@code null}.
     * @param  custom the custom specification to compose via
     *                {@link Specification#and(Specification)};
     *                may be {@code null}.
     * @return        a specification rendering the request and
     *                composed with the custom spec when non-null;
     *                never {@code null}.
     */
    public Specification<E> build(final FilterRequest filter, final @Nullable Specification<E> custom) {

        Objects.requireNonNull(filter, FILTER_ARG);
        final Specification<E> request = requestSpec(filter);

        if (custom == null) {

            return request;
        }
        return request.and(custom);
    }

    /**
     * Translates the given filter request into a JPA
     * {@link Specification} with no custom-spec composition.
     *
     * <p>
     * Convenience overload equivalent to
     * {@code build(filter, null)}.
     * </p>
     *
     * @param  filter the filter request to translate; never
     *                {@code null}.
     * @return        a specification rendering the request; never
     *                {@code null}.
     */
    public Specification<E> build(final FilterRequest filter) {

        return build(filter, null);
    }

    /**
     * Translates the given filter request into a JPA
     * {@link Specification}, optionally composed with a custom
     * specification, and additionally rewrites any
     * {@code _searchRank} ordering directives in the supplied
     * framework {@code Order} into a JPA
     * {@code ORDER BY ts_rank(searchVector, plainto_tsquery(...))}
     * clause emitted on the underlying {@link CriteriaQuery}.
     *
     * <p>
     * Wire form: {@code ?searchVectorMatches=rocket&sort=_searchRank,desc}.
     * The synthetic sort key is recognised only when the request
     * also carries a {@code MATCHES} criterion on the synthetic
     * {@code searchVector} property — without a search term, there
     * is nothing to rank against. The Spring Data sort produced by
     * {@code SpringDataPaginationBridge.toSpringSort} skips the
     * {@code _searchRank} entry so the underlying SQL stays
     * well-formed.
     * </p>
     *
     * @param  filter the filter request to translate; never
     *                {@code null}.
     * @param  custom the custom specification to compose via
     *                {@link Specification#and(Specification)};
     *                may be {@code null}.
     * @param  order  the framework ordering possibly carrying a
     *                {@code _searchRank} sort entry; never
     *                {@code null}.
     * @return        a specification rendering the request, the
     *                rank-ordering directive, and (when supplied)
     *                the custom spec; never {@code null}.
     */
    public Specification<E> build(
        final FilterRequest filter, final @Nullable Specification<E> custom,
        final dev.daymor.ultimanexus.jvm.application.contract.pagination.Order<E> order) {

        Objects.requireNonNull(filter, FILTER_ARG);
        Objects.requireNonNull(order, "order");
        final Specification<E> base = build(filter, custom);
        final List<Sort<? super E>> rankSorts = collectRankSorts(order);

        if (rankSorts.isEmpty()) {

            return base;
        }
        final String searchTerm = findSearchTerm(filter);

        if (searchTerm == null) {

            return base;
        }
        return base.and(rankOrderingSpec(rankSorts, searchTerm));
    }

    private Specification<E> requestSpec(final FilterRequest filter) {

        if (filter.isEmpty()) {

            return (root, query, builder) -> null;
        }
        return (root, query, builder) -> combine(filter, root, query, builder, registry);
    }

    private static Predicate combine(
        final FilterRequest filter, final Root<?> root, final @Nullable CommonAbstractCriteria query,
        final CriteriaBuilder builder, final InverseRelationshipRegistry registry) {

        final List<FilterCriterion> criteria = filter.criteria();
        final int maxCriteria = FilterRuntimePropertiesHolder.current().maxFilterCriteria();

        if (criteria.size() > maxCriteria) {

            throw new InvalidInputException("Filter request carries "
                + criteria.size()
                + " criteria but the configured maximum is "
                + maxCriteria
                + " (ultima-nexus.filter.max-filter-criteria) — reduce the number of filter parameters");
        }
        final List<Predicate> predicates = new ArrayList<>(criteria.size());

        for (final FilterCriterion criterion: criteria) {

            predicates.add(renderCriterion(criterion, root, query, builder, registry));
        }
        final Predicate[] array = predicates.toArray(new Predicate[0]);

        if (filter.combineWithOr()) {

            return builder.or(array);
        }
        return builder.and(array);
    }

    private static Predicate renderCriterion(
        final FilterCriterion criterion, final Root<?> root, final @Nullable CommonAbstractCriteria query,
        final CriteriaBuilder builder, final InverseRelationshipRegistry registry) {

        try {

            return CriterionPredicateFactory.render(criterion, root, query, builder, registry);
        } catch (final IllegalArgumentException ex) {

            throw new InvalidInputException("Invalid filter criterion '"
                + criterion.field()
                + "' (operator "
                + criterion.operator()
                + "): "
                + ex.getMessage(), ex);
        }
    }

    private static <E> List<Sort<? super E>> collectRankSorts(
        final dev.daymor.ultimanexus.jvm.application.contract.pagination.Order<E> order) {

        if (order.isUnsorted()) {

            return List.of();
        }
        final List<Sort<? super E>> rankSorts = new ArrayList<>();

        for (final Sort<? super E> sort: order) {

            if (FullTextSearchFunctionContributor.SEARCH_RANK_SORT_KEY.equals(sort.property())) {

                rankSorts.add(sort);
            }
        }
        return rankSorts;
    }

    private static @Nullable String findSearchTerm(final FilterRequest filter) {

        for (final FilterCriterion criterion: filter.criteria()) {

            if (criterion.operator() != Operator.MATCHES || !SEARCH_VECTOR_PATH.equals(criterion.field())) {

                continue;
            }

            if (criterion.values().isEmpty()) {

                continue;
            }
            final Object first = criterion.values().get(0);

            if (first instanceof final String string) {

                return string;
            }
        }
        return null;
    }

    private Specification<E> rankOrderingSpec(final List<Sort<? super E>> rankSorts, final String searchTerm) {

        return (root, query, builder) -> appendRankOrdering(root, query, builder, rankSorts, searchTerm);
    }

    private static @Nullable Predicate appendRankOrdering(
        final Root<?> root, final @Nullable CriteriaQuery<?> query, final CriteriaBuilder builder,
        final List<? extends Sort<?>> rankSorts, final String searchTerm) {

        if (query == null) {

            return null;
        }
        final List<Order> existing = new ArrayList<>(query.getOrderList());
        final Path<?> searchVectorPath = root.get(SEARCH_VECTOR_PATH);
        final Expression<Float> rankExpression = builder.function(FullTextSearchFunctionContributor.FTS_RANK,
            Float.class, searchVectorPath, builder.literal(searchTerm));

        for (final Sort<?> rankSort: rankSorts) {

            if (rankSort.direction() == Direction.ASC) {

                existing.add(builder.asc(rankExpression));
            } else {

                existing.add(builder.desc(rankExpression));
            }
        }
        query.orderBy(existing);
        return null;
    }
}

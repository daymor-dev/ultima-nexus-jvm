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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.RelationshipFilters;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationshipSql;

/**
 * The relationships a reactive R2DBC entity's filter paths may start at, resolved without blocking.
 *
 * <p>
 * The reactive counterpart of {@link RelationshipFilters#resolve}: a criterion such as {@code company.name} is
 * replaced by one on the table's own foreign key or identifier. The related rows come from the related entity's own
 * reactive output port, so its tenant, owner and soft-delete restriction apply; the owners reaching them are read
 * with one statement from {@link RelationshipSql} over the {@link DatabaseClient}. Each lookup is bounded by
 * {@link RelationshipFilters#MAX_ROWS}, exceeding it fails the stream with an
 * {@code InvalidInputException}.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcRelationships relationships = R2dbcRelationships.of(RelationshipFilters.builder().toOne("company").build(),
 *     Map.of("company", R2dbcRelationships.RelatedRows.of(companyPorts::getObject)));
 *
 * Mono<FilterRequest> resolved = relationships.resolve(request, databaseClient);
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcQueryExecutor
 * @since  0.9.0
 */
public final class R2dbcRelationships {

    /** The relationships registered, none for an entity that reaches through none. */
    private static final R2dbcRelationships UNRESOLVING
        = new R2dbcRelationships(RelationshipFilters.builder().build(), Map.of());

    /** The relationships a filter path may start at. */
    private final RelationshipFilters registered;

    /** The related rows of each relationship, by the relationship's name. */
    private final Map<String, RelatedRows> related;

    private R2dbcRelationships(final RelationshipFilters relationships, final Map<String, RelatedRows> relatedRows) {

        this.registered = relationships;
        this.related = Map.copyOf(relatedRows);
    }

    /**
     * Returns the relationships and the lookups of their related rows.
     *
     * @param  relationships the relationships a filter path may start at.
     * @param  relatedRows   the related rows of each relationship, by the relationship's name.
     * @return               the resolution.
     */
    public static
        R2dbcRelationships of(final RelationshipFilters relationships, final Map<String, RelatedRows> relatedRows) {

        return new R2dbcRelationships(relationships, relatedRows);
    }

    static R2dbcRelationships none() {

        return UNRESOLVING;
    }

    /**
     * Replaces every criterion of a request that reaches through a relationship.
     *
     * @param  filter the request.
     * @param  client the client the owner statements run through.
     * @return        the request with no such criterion left; the argument itself when it had none.
     */
    Mono<FilterRequest> resolve(final FilterRequest filter, final DatabaseClient client) {

        final List<RelationshipFilters.Nested> nested = registered.nested(filter);

        if (nested.isEmpty()) {

            return Mono.just(filter);
        }
        return Flux.fromIterable(nested)
            .concatMap(criterion -> matching(criterion, client))
            .collectMap(Map.Entry::getKey, Map.Entry::getValue, LinkedHashMap::new)
            .map(replacements -> registered.replace(filter, replacements));
    }

    private Mono<Map.Entry<Integer, FilterCriterion>> matching(
        final RelationshipFilters.Nested criterion, final DatabaseClient client) {

        final RelatedRows rows = Objects.requireNonNull(related.get(criterion.relationship().name()),
            () -> "No related rows are registered for relationship '" + criterion.relationship().name() + "'");
        final Mono<List<?>> ids
            = rows.ids(criterion.related(), RelationshipFilters.MAX_ROWS + 1).map(RelationshipFilters::bounded);
        final Mono<List<?>> resolved;

        if (criterion.needsOwnerLookup()) {

            resolved = ids.flatMap(relatedIds -> owners(criterion.relationship(), relatedIds, client));
        } else {

            resolved = ids;
        }
        return resolved.map(found -> Map.entry(criterion.index(), criterion.matching(found)));
    }

    private static Mono<List<?>> owners(
        final RelationshipFilters.Relationship relationship, final List<?> relatedIds, final DatabaseClient client) {

        if (relatedIds.isEmpty()) {

            return Mono.just(List.of());
        }
        return client.sql(RelationshipSql.ownerIds(relationship))
            .bind(RelationshipSql.IDS_PARAM, relatedIds)
            .bind(RelationshipSql.LIMIT_PARAM, RelationshipFilters.MAX_ROWS + 1)
            .map((row, metadata) -> Objects.requireNonNull(row.get(0), "An owner row carries its identifier."))
            .all()
            .collectList()
            .map(RelationshipFilters::bounded);
    }

    /** Looks up the identifiers of the related rows of one relationship that satisfy a filter. */
    @FunctionalInterface
    public interface RelatedRows {

        /**
         * Returns the related entity's reactive output port as a lookup.
         *
         * <p>
         * The port applies the related entity's own tenant, owner and soft-delete restriction, so the lookup can
         * never match on a row the caller may not read. The port is taken as a supplier so the owner's adapter can
         * name the related port without being constructed after it.
         * </p>
         *
         * {@snippet :
         *
         * R2dbcRelationships.RelatedRows companies = R2dbcRelationships.RelatedRows.of(companyPorts::getObject);
         * }
         *
         * @param  port supplies the related entity's output port.
         * @param  <I>  the related entity's identifier type.
         * @param  <M>  the related entity's model type.
         * @return      the lookup, answering the identifiers of the first rows the port returns for a filter.
         */
        static <I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> RelatedRows of(
            final Supplier<? extends ReactiveOutputPortFindAllFiltered<I, M>> port) {

            return (
                filter, limit) -> ReactorFlow
                    .toFlux(
                        port.get()
                            .findAll(filter,
                                FindAllQuery.of(new OffsetPageRequest(PageRequest.FIRST_PAGE, limit, false),
                                    Order.<M>unsorted())))
                    .<Object>map(Identifiable::getId)
                    .collectList()
                    .map(List::copyOf);
        }

        /**
         * Returns the identifiers of the related rows that satisfy a filter.
         *
         * @param  filter the filter the related rows must satisfy.
         * @param  limit  the most identifiers to return.
         * @return        the identifiers, at most {@code limit}.
         */
        Mono<List<?>> ids(FilterRequest filter, int limit);
    }
}

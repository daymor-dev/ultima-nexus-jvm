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

package dev.daymor.ultimanexus.jvm.application.contract.filter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Resolves the filter criteria that reach through a relationship into criteria on the entity's own row, for the
 * stores whose queries can only name the columns of the table they read.
 *
 * <p>
 * A criterion such as {@code company.name = 'Acme'} names a column of another table. A relational store reads one
 * table per query, so the criterion is answered in two steps: the related rows satisfying the rest of the path
 * ({@code name = 'Acme'}) are looked up first, and the criterion is replaced by one the owner's own row can answer —
 * the foreign key of a to-one ({@code company.id IN (...)}), or the owner's identifier among the owners the join table
 * or the child rows point at ({@code id IN (...)}). The meaning is the one a join gives: an owner matches when a
 * related row satisfies the predicate, so a negated operator still asks for a related row that satisfies it.
 * </p>
 *
 * <p>
 * Neither step reads a table directly on behalf of the caller. The related rows come from a {@link Lookups} supplied
 * by the adapter, which asks the related entity's own output port, so the tenant, the row owner and the soft-delete
 * restriction of the related entity apply to the lookup exactly as they do to a read of that entity — a caller can
 * never learn, by filtering, a value of a row it may not read. Table and column names are the literals the
 * generator wrote from the mapping, and every value is bound. Each lookup is bounded by {@link #MAX_ROWS}: a
 * predicate matching more rows is refused as invalid input rather than truncated, which would answer a different
 * question than the one asked.
 * </p>
 *
 * <p>
 * A path that matches nothing becomes the criterion {@code id IS NULL}, which no row satisfies, so the replacement is
 * correct under AND and under OR alike. The blocking {@link #resolve} drives the two steps itself; a reactive store
 * drives them with {@link #nested}, {@link Nested#needsOwnerLookup} and {@link #replace}.
 * </p>
 *
 * {@snippet :
 *
 * RelationshipFilters filters = RelationshipFilters.builder()
 *     .toOne("company")
 *     .joinTable("tags", new RelationshipFilters.Link("article_tag", "article_id", "tag_id"))
 *     .inverseKey("comments", "comment", "article_id")
 *     .build();
 *
 * FilterRequest resolved = filters.resolve(request, lookups);
 * }
 *
 * @author Malcolm Rozé
 * @see    FilterRequest
 * @since  0.9.0
 */
public final class RelationshipFilters {

    /** The most related rows, and the most owner identifiers, one nested criterion may stand for. */
    public static final int MAX_ROWS = 10_000;

    /** The identifier property every entity exposes. */
    private static final String ID = "id";

    /** The separator of a nested filter path. */
    private static final char SEPARATOR = '.';

    /** The criterion no row satisfies: an identifier is never null. */
    private static final FilterCriterion MATCHES_NOTHING = FilterCriterion.of(ID, Operator.IS_NULL);

    /** The registered relationships, by the name a filter path starts with. */
    private final Map<String, Relationship> relationships;

    private RelationshipFilters(final Map<String, Relationship> registered) {

        this.relationships = Collections.unmodifiableMap(new LinkedHashMap<>(registered));
    }

    /**
     * Starts a registry.
     *
     * @return an empty builder.
     */
    public static Builder builder() {

        return new Builder();
    }

    /**
     * Returns whether any relationship is registered.
     *
     * @return {@code true} when the registry resolves at least one path.
     */
    public boolean isEmpty() {

        return relationships.isEmpty();
    }

    /**
     * Finds the criteria of a request that reach through a registered relationship.
     *
     * <p>
     * The identifier of a to-one ({@code company.id}) is not one of them: the owner's row holds it as the foreign key.
     * </p>
     *
     * {@snippet :
     *
     * for (RelationshipFilters.Nested nested: filters.nested(request)) {
     *
     *     FilterRequest related = nested.related();
     * }
     * }
     *
     * @param  filter the request to inspect.
     * @return        the nested criteria, in request order.
     */
    public List<Nested> nested(final FilterRequest filter) {

        final List<Nested> found = new ArrayList<>();

        for (int index = 0; index < filter.criteria().size(); index++) {

            final FilterCriterion criterion = filter.criteria().get(index);
            final int dot = criterion.field().indexOf(SEPARATOR);

            if (dot <= 0) {

                continue;
            }
            final Relationship relationship = relationships.get(criterion.field().substring(0, dot));
            final String rest = criterion.field().substring(dot + 1);

            if (relationship == null || relationship.kind() == Kind.TO_ONE && ID.equals(rest)) {

                continue;
            }
            found.add(new Nested(index, relationship,
                FilterRequest.of(new FilterCriterion(rest, criterion.operator(), criterion.values()))));
        }
        return List.copyOf(found);
    }

    /**
     * Replaces the nested criteria of a request by the criteria resolved for them.
     *
     * @param  filter       the request.
     * @param  replacements the replacement of each nested criterion, by its {@link Nested#index() index}.
     * @return              the request with the replacements in place, in the same combination.
     */
    public FilterRequest replace(final FilterRequest filter, final Map<Integer, FilterCriterion> replacements) {

        final List<FilterCriterion> criteria = new ArrayList<>(filter.criteria());

        for (final Map.Entry<Integer, FilterCriterion> replacement: replacements.entrySet()) {

            criteria.set(replacement.getKey(), replacement.getValue());
        }
        return new FilterRequest(criteria, filter.combineWithOr());
    }

    /**
     * Resolves every nested criterion of a request with blocking lookups.
     *
     * @param  filter  the request.
     * @param  lookups the related rows and owner identifiers.
     * @return         the request with no nested criterion left; the argument itself when it had none.
     */
    public FilterRequest resolve(final FilterRequest filter, final Lookups lookups) {

        final List<Nested> nested = nested(filter);

        if (nested.isEmpty()) {

            return filter;
        }
        final Map<Integer, FilterCriterion> replacements = new LinkedHashMap<>();

        for (final Nested criterion: nested) {

            List<?> ids = bounded(lookups.relatedIds(criterion.relationship(), criterion.related(), MAX_ROWS + 1));

            if (criterion.needsOwnerLookup() && !ids.isEmpty()) {

                ids = bounded(lookups.ownerIds(criterion.relationship(), ids, MAX_ROWS + 1));
            }
            replacements.put(criterion.index(), criterion.matching(ids));
        }
        return replace(filter, replacements);
    }

    /**
     * Refuses a lookup that returned more rows than a nested criterion may stand for.
     *
     * @param  ids                   the identifiers a lookup returned, at most {@link #MAX_ROWS} plus one.
     * @return                       the same identifiers.
     * @throws InvalidInputException when more than {@link #MAX_ROWS} came back.
     */
    public static List<?> bounded(final List<?> ids) {

        if (ids.size() > MAX_ROWS) {

            throw new InvalidInputException("A filter on a related row matches more than "
                + MAX_ROWS
                + " rows; narrow it so that it selects fewer.");
        }
        return ids;
    }

    /** How an owner row reaches its related rows. */
    public enum Kind {

        /** The owner row holds the related row's identifier as a foreign key. */
        TO_ONE,

        /** A join table holds one row per owner and related row. */
        JOIN_TABLE,

        /** The related rows hold the owner's identifier as a foreign key. */
        INVERSE_KEY
    }

    /**
     * One registered relationship.
     *
     * @param name         the name a filter path starts with.
     * @param kind         how the owner reaches the related rows.
     * @param table        the join table, or the table of the related rows; empty for a to-one.
     * @param ownerColumn  the column naming the owner: in the join table, or the foreign key of the related rows;
     *                     empty for a to-one.
     * @param targetColumn the join table's column naming the related row; empty otherwise.
     */
    public record Relationship(String name, Kind kind, String table, String ownerColumn, String targetColumn) {

        /**
         * Validates the registration.
         *
         * @param name         the name a filter path starts with.
         * @param kind         how the owner reaches the related rows.
         * @param table        the join table or the related rows' table, empty for a to-one.
         * @param ownerColumn  the column naming the owner, empty for a to-one.
         * @param targetColumn the join table's column naming the related row, empty otherwise.
         */
        public Relationship {

            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(table, "table");
            Objects.requireNonNull(ownerColumn, "ownerColumn");
            Objects.requireNonNull(targetColumn, "targetColumn");

            if (name.isBlank()) {

                throw new IllegalArgumentException("name must not be blank");
            }
        }
    }

    /**
     * One criterion of a request that reaches through a relationship.
     *
     * @param index        the position of the criterion in the request.
     * @param relationship the relationship it reaches through.
     * @param related      the filter the related rows must satisfy: the rest of the path with the criterion's
     *                     operator and values.
     */
    public record Nested(int index, Relationship relationship, FilterRequest related) {

        /**
         * Returns whether the related rows' identifiers still have to be turned into the owners' identifiers.
         *
         * @return {@code false} for a to-one, whose owner row holds the related identifier itself.
         */
        public boolean needsOwnerLookup() {

            return relationship.kind() != Kind.TO_ONE;
        }

        /**
         * Returns the criterion on the owner's own row that stands for this one.
         *
         * @param  ids the identifiers of the related rows for a to-one, the identifiers of the owners otherwise.
         * @return     the criterion; one no row satisfies when {@code ids} is empty.
         */
        public FilterCriterion matching(final List<?> ids) {

            if (ids.isEmpty()) {

                return MATCHES_NOTHING;
            }
            final String field;

            if (relationship.kind() == Kind.TO_ONE) {

                field = relationship.name() + SEPARATOR + ID;
            } else {

                field = ID;
            }
            return FilterCriterion.in(field, Operator.IN, new ArrayList<>(ids));
        }
    }

    /**
     * A join table and the columns naming its two sides.
     *
     * @param table        the join table.
     * @param ownerColumn  the column naming the owner.
     * @param targetColumn the column naming the related row.
     */
    public record Link(String table, String ownerColumn, String targetColumn) {}

    /** The two lookups a resolution needs, both bounded by the {@code limit} they are given. */
    public interface Lookups {

        /** The lookups of a registry with no relationship: nothing is ever asked of them. */
        Lookups NONE = of(Map.of(), (relationship, relatedIds, limit) -> List.of());

        /**
         * Returns the identifiers of the related rows that satisfy a filter.
         *
         * <p>
         * An implementation asks the related entity's own output port, so its confinement applies.
         * </p>
         *
         * {@snippet :
         *
         * List<?> ids = lookups.relatedIds(relationship, related, RelationshipFilters.MAX_ROWS + 1);
         * }
         *
         * @param  relationship the relationship the criterion reaches through.
         * @param  related      the filter the related rows must satisfy.
         * @param  limit        the most identifiers to return.
         * @return              the identifiers, at most {@code limit}.
         */
        List<?> relatedIds(Relationship relationship, FilterRequest related, int limit);

        /**
         * Returns the identifiers of the owners that reach any of the related rows.
         *
         * {@snippet :
         *
         * List<?> owners = lookups.ownerIds(relationship, relatedIds, RelationshipFilters.MAX_ROWS + 1);
         * }
         *
         * @param  relationship the relationship, never a to-one.
         * @param  relatedIds   the related rows' identifiers.
         * @param  limit        the most identifiers to return.
         * @return              the distinct owner identifiers, at most {@code limit}.
         */
        List<?> ownerIds(Relationship relationship, List<?> relatedIds, int limit);

        /**
         * Combines the related-row lookup of each relationship with the store's owner lookup.
         *
         * {@snippet :
         *
         * RelationshipFilters.Lookups lookups = RelationshipFilters.Lookups.of(Map.of("company", companies), owners);
         * }
         *
         * @param  related the related rows of each relationship, by the relationship's name.
         * @param  owners  the store's owner lookup.
         * @return         the lookups.
         */
        static Lookups of(final Map<String, RelatedRows> related, final OwnerRows owners) {

            final Map<String, RelatedRows> rows = Map.copyOf(related);
            return new Lookups() {

                @Override
                public
                    List<?> relatedIds(final Relationship relationship, final FilterRequest filter, final int limit) {

                    final RelatedRows lookup = rows.get(relationship.name());

                    if (lookup == null) {

                        throw new IllegalStateException(
                            "No related rows are registered for relationship '" + relationship.name() + "'");
                    }
                    return lookup.ids(filter, limit);
                }

                @Override
                public List<?> ownerIds(final Relationship relationship, final List<?> relatedIds, final int limit) {

                    return owners.ids(relationship, relatedIds, limit);
                }
            };
        }
    }

    /** Returns the identifiers of the related rows of one relationship that satisfy a filter. */
    @FunctionalInterface
    public interface RelatedRows {

        /**
         * Returns the identifiers of the related rows that satisfy a filter.
         *
         * {@snippet :
         *
         * RelationshipFilters.RelatedRows companies = (filter, limit) -> idsOf(companyPort, filter, limit);
         * }
         *
         * @param  filter the filter the related rows must satisfy.
         * @param  limit  the most identifiers to return.
         * @return        the identifiers, at most {@code limit}.
         */
        List<?> ids(FilterRequest filter, int limit);
    }

    /** Returns the identifiers of the owners that reach any of a relationship's related rows. */
    @FunctionalInterface
    public interface OwnerRows {

        /**
         * Returns the distinct identifiers of the owners that reach any of the related rows.
         *
         * {@snippet :
         *
         * RelationshipFilters.OwnerRows owners = (relationship, ids, limit) -> select(relationship, ids, limit);
         * }
         *
         * @param  relationship the relationship, never a to-one.
         * @param  relatedIds   the related rows' identifiers.
         * @param  limit        the most identifiers to return.
         * @return              the owner identifiers, at most {@code limit}.
         */
        List<?> ids(Relationship relationship, List<?> relatedIds, int limit);
    }

    /** Collects the registrations. */
    public static final class Builder {

        /** The registrations so far. */
        private final Map<String, Relationship> registered = new LinkedHashMap<>();

        private Builder() {

            // Created through RelationshipFilters.builder()
        }

        /**
         * Registers a to-one relationship, held on the owner's row as the foreign key {@code <name>_id}.
         *
         * @param  name the relationship's property name.
         * @return      this builder.
         */
        public Builder toOne(final String name) {

            return add(new Relationship(name, Kind.TO_ONE, "", "", ""));
        }

        /**
         * Registers a relationship held in a join table.
         *
         * {@snippet :
         *
         * RelationshipFilters.builder().toOne("company");
         * }
         *
         * @param  name the relationship's property name.
         * @param  link the join table and its two columns.
         * @return      this builder.
         */
        public Builder joinTable(final String name, final Link link) {

            return add(new Relationship(name, Kind.JOIN_TABLE, link.table(), link.ownerColumn(), link.targetColumn()));
        }

        /**
         * Registers a relationship whose related rows hold the owner's identifier.
         *
         * @param  name      the inverse side's name in a filter path.
         * @param  table     the table of the related rows.
         * @param  keyColumn the related rows' foreign key naming the owner.
         * @return           this builder.
         */
        public Builder inverseKey(final String name, final String table, final String keyColumn) {

            return add(new Relationship(name, Kind.INVERSE_KEY, table, keyColumn, ""));
        }

        /**
         * Builds the registry.
         *
         * @return the registry.
         */
        public RelationshipFilters build() {

            return new RelationshipFilters(registered);
        }

        private Builder add(final Relationship relationship) {

            if (registered.putIfAbsent(relationship.name(), relationship) != null) {

                throw new IllegalArgumentException("Relationship '" + relationship.name() + "' is registered twice");
            }
            return this;
        }
    }
}

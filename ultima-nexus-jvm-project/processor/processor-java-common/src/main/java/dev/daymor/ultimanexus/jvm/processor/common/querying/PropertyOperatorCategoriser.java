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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Maps a property's Java type to its type-driven default operator
 * set.
 *
 * <p>
 * Categorisation rules:
 * </p>
 * <ul>
 * <li>{@code String} → the full string family: {@code EQ, NEQ,
 * LIKE, STARTS_WITH, ENDS_WITH, CONTAINS, IN}, the
 * case-insensitive {@code I_*} family ({@code I_EQ, I_NEQ,
 * I_LIKE, I_STARTS_WITH, I_ENDS_WITH, I_CONTAINS}), and the
 * negation variants ({@code NOT_LIKE, NOT_STARTS_WITH,
 * NOT_ENDS_WITH, NOT_CONTAINS, NOT_IN, NOT_I_LIKE,
 * NOT_I_STARTS_WITH, NOT_I_ENDS_WITH, NOT_I_CONTAINS}).</li>
 * <li>{@code Boolean} (boxed or primitive) → {@code EQ, NEQ}.</li>
 * <li>Numeric / temporal scalars (boxed numbers, {@code Number}
 * subtypes, {@code java.time.*}, {@code java.util.Date},
 * {@code java.sql.{Date,Time,Timestamp}}, {@code BigDecimal},
 * {@code BigInteger}, {@code Character}, primitive numerics) →
 * {@code EQ, NEQ, GT, GTE, LT, LTE, BETWEEN, NOT_BETWEEN}.</li>
 * <li>Enum types → {@code EQ, NEQ, IN, NOT_IN}.</li>
 * <li>{@code UUID} and other identity-style scalars →
 * {@code EQ, NEQ, IN, NOT_IN}.</li>
 * <li>Anything else → {@code EQ, NEQ} as a conservative
 * fallback.</li>
 * </ul>
 *
 * <p>
 * Collection-level operator sets are also exposed as constants for
 * resolvers that detect relationship-collection / element-collection
 * properties: {@link #COLLECTION_CARDINALITY_OPS} (size +
 * emptiness checks), {@link #COLLECTION_BASIC_OPS} (membership +
 * cardinality for {@code Set<scalar>} / {@code List<scalar>}).
 * </p>
 *
 * <p>
 * Operator names are returned as plain {@code String}s rather
 * than the {@code Operator} enum so the categorisation logic
 * stays free of any compile-time coupling to the enum's concrete
 * shape.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class PropertyOperatorCategoriser {

    /** Operator name: equality. */
    public static final String EQ = "EQ";

    /** Operator name: inequality. */
    public static final String NEQ = "NEQ";

    /** Operator name: SQL LIKE with wildcards. */
    public static final String LIKE = "LIKE";

    /** Operator name: prefix match. */
    public static final String STARTS_WITH = "STARTS_WITH";

    /** Operator name: suffix match. */
    public static final String ENDS_WITH = "ENDS_WITH";

    /** Operator name: set membership. */
    public static final String IN = "IN";

    /** Operator name: greater than. */
    public static final String GT = "GT";

    /** Operator name: greater than or equal. */
    public static final String GTE = "GTE";

    /** Operator name: less than. */
    public static final String LT = "LT";

    /** Operator name: less than or equal. */
    public static final String LTE = "LTE";

    /** Operator name: inclusive range. */
    public static final String BETWEEN = "BETWEEN";

    /** Operator name: nullity check. */
    public static final String IS_NULL = "IS_NULL";

    /** Operator name: not-null check. */
    public static final String IS_NOT_NULL = "IS_NOT_NULL";

    /** Operator name: string substring match ({@code field LIKE '%value%'}). */
    public static final String CONTAINS = "CONTAINS";

    /** Operator name: collection element membership ({@code value MEMBER OF field}). */
    public static final String MEMBER_OF = "MEMBER_OF";

    /** Operator name: collection contains every supplied value. */
    public static final String CONTAINS_ALL = "CONTAINS_ALL";

    /** Operator name: case-insensitive equality. */
    public static final String I_EQ = "I_EQ";

    /** Operator name: case-insensitive inequality. */
    public static final String I_NEQ = "I_NEQ";

    /** Operator name: case-insensitive {@code LIKE}. */
    public static final String I_LIKE = "I_LIKE";

    /** Operator name: case-insensitive prefix match. */
    public static final String I_STARTS_WITH = "I_STARTS_WITH";

    /** Operator name: case-insensitive suffix match. */
    public static final String I_ENDS_WITH = "I_ENDS_WITH";

    /** Operator name: case-insensitive substring match. */
    public static final String I_CONTAINS = "I_CONTAINS";

    /** Operator name: negation of {@link #LIKE}. */
    public static final String NOT_LIKE = "NOT_LIKE";

    /** Operator name: negation of {@link #STARTS_WITH}. */
    public static final String NOT_STARTS_WITH = "NOT_STARTS_WITH";

    /** Operator name: negation of {@link #ENDS_WITH}. */
    public static final String NOT_ENDS_WITH = "NOT_ENDS_WITH";

    /** Operator name: negation of {@link #CONTAINS}. */
    public static final String NOT_CONTAINS = "NOT_CONTAINS";

    /** Operator name: negation of {@link #IN}. */
    public static final String NOT_IN = "NOT_IN";

    /** Operator name: negation of {@link #BETWEEN}. */
    public static final String NOT_BETWEEN = "NOT_BETWEEN";

    /** Operator name: negation of {@link #I_LIKE}. */
    public static final String NOT_I_LIKE = "NOT_I_LIKE";

    /** Operator name: negation of {@link #I_STARTS_WITH}. */
    public static final String NOT_I_STARTS_WITH = "NOT_I_STARTS_WITH";

    /** Operator name: negation of {@link #I_ENDS_WITH}. */
    public static final String NOT_I_ENDS_WITH = "NOT_I_ENDS_WITH";

    /** Operator name: negation of {@link #I_CONTAINS}. */
    public static final String NOT_I_CONTAINS = "NOT_I_CONTAINS";

    /** Operator name: collection cardinality equals. */
    public static final String SIZE_EQ = "SIZE_EQ";

    /** Operator name: collection cardinality greater than. */
    public static final String SIZE_GT = "SIZE_GT";

    /** Operator name: collection cardinality greater than or equal. */
    public static final String SIZE_GTE = "SIZE_GTE";

    /** Operator name: collection cardinality less than. */
    public static final String SIZE_LT = "SIZE_LT";

    /** Operator name: collection cardinality less than or equal. */
    public static final String SIZE_LTE = "SIZE_LTE";

    /** Operator name: collection is empty. */
    public static final String IS_EMPTY = "IS_EMPTY";

    /** Operator name: collection is not empty. */
    public static final String IS_NOT_EMPTY = "IS_NOT_EMPTY";

    /** Operator name: PostgreSQL full-text search match. */
    public static final String MATCHES = "MATCHES";

    /** Type-driven defaults for {@code String} properties. */
    public static final Set<String> STRING_OPS = ordered(EQ, NEQ, LIKE, STARTS_WITH, ENDS_WITH, CONTAINS, IN, I_EQ,
        I_NEQ, I_LIKE, I_STARTS_WITH, I_ENDS_WITH, I_CONTAINS, NOT_LIKE, NOT_STARTS_WITH, NOT_ENDS_WITH, NOT_CONTAINS,
        NOT_IN, NOT_I_LIKE, NOT_I_STARTS_WITH, NOT_I_ENDS_WITH, NOT_I_CONTAINS);

    /** Type-driven defaults for numeric and temporal properties. */
    public static final Set<String> COMPARABLE_OPS = ordered(EQ, NEQ, GT, GTE, LT, LTE, BETWEEN, NOT_BETWEEN);

    /** Type-driven defaults for {@code Boolean} properties. */
    public static final Set<String> BOOLEAN_OPS = ordered(EQ, NEQ);

    /** Type-driven defaults for enum-typed properties. */
    public static final Set<String> ENUM_OPS = ordered(EQ, NEQ, IN, NOT_IN);

    /** Type-driven defaults for opaque identity-style scalar properties (e.g., {@code UUID}). */
    public static final Set<String> IDENTITY_OPS = ordered(EQ, NEQ, IN, NOT_IN);

    /** Conservative fallback when no other category matches. */
    public static final Set<String> FALLBACK_OPS = ordered(EQ, NEQ);

    /** Operators added on top of the type-driven set when the property is nullable. */
    public static final Set<String> NULLABILITY_OPS = ordered(IS_NULL, IS_NOT_NULL);

    /** Cardinality + emptiness operators registered on every collection-typed property. */
    public static final Set<String> COLLECTION_CARDINALITY_OPS
        = ordered(SIZE_EQ, SIZE_GT, SIZE_GTE, SIZE_LT, SIZE_LTE, IS_EMPTY, IS_NOT_EMPTY);

    /** Operator set for {@code Collection<scalar>} / {@code Set<scalar>} element collections. */
    public static final Set<String> COLLECTION_BASIC_OPS
        = ordered(MEMBER_OF, CONTAINS_ALL, SIZE_EQ, SIZE_GT, SIZE_GTE, SIZE_LT, SIZE_LTE, IS_EMPTY, IS_NOT_EMPTY);

    /**
     * Operators registered on the synthetic {@code searchVector}
     * property of an entity that declares
     * {@code @Schema(searchable = ...)} or annotates at least one
     * field with {@code @Searchable}.
     */
    public static final Set<String> SEARCHABLE_OPS = ordered(MATCHES);

    /** FQNs of types categorised as numeric / temporal scalars. */
    private static final Set<String> COMPARABLE_FQNS = Set.of("java.time.Instant", "java.time.LocalDate",
        "java.time.LocalDateTime", "java.time.LocalTime", "java.time.OffsetDateTime", "java.time.ZonedDateTime",
        "java.time.OffsetTime", "java.time.Year", "java.time.YearMonth", "java.time.MonthDay", "java.time.Duration",
        "java.time.Period", "java.util.Date", "java.sql.Date", "java.sql.Time", "java.sql.Timestamp",
        "java.math.BigDecimal", "java.math.BigInteger", "java.lang.Character");

    /** FQNs of types categorised as identity-style scalars (UUID and friends). */
    private static final Set<String> IDENTITY_FQNS = Set.of("java.util.UUID");

    /** The {@code java.lang.String} FQN. */
    private static final String STRING_FQN = "java.lang.String";

    /** The {@code java.lang.Boolean} FQN. */
    private static final String BOOLEAN_FQN = "java.lang.Boolean";

    /** Lookup table for single-FQN-to-operator-set matches that produce a deterministic category. */
    private static final Map<String, Set<String>> SINGLE_FQN_OPS
        = Map.of(STRING_FQN, STRING_OPS, BOOLEAN_FQN, BOOLEAN_OPS);

    private PropertyOperatorCategoriser() {

        // Not instantiable
    }

    /**
     * Returns the operators a type supports, matched by its qualified name.
     *
     * <p>
     * Shared with the language-neutral categoriser so both front ends answer with
     * the same vocabulary and a new operator is registered in exactly one place.
     * </p>
     *
     * @param  fqn the type's qualified name
     * @return     the operator names, or an empty set when the name is unknown
     */
    static Set<String> fqnLookup(final String fqn) {

        final Set<String> singleMatch = SINGLE_FQN_OPS.get(fqn);

        if (singleMatch != null) {

            return singleMatch;
        }
        return collectionLookup(fqn);
    }

    private static Set<String> collectionLookup(final String fqn) {

        if (COMPARABLE_FQNS.contains(fqn)) {

            return COMPARABLE_OPS;
        }

        if (IDENTITY_FQNS.contains(fqn)) {

            return IDENTITY_OPS;
        }
        return Set.of();
    }

    /**
     * Returns an immutable set that iterates in the declared order.
     *
     * <p>
     * The JDK leaves the iteration order of {@code Set.of} unspecified, and
     * these sets are emitted into generated sources, so a set built with it
     * would reorder the generated operators between builds.
     * </p>
     *
     * @param  operators the operator names, in the order they are emitted.
     * @return           the order-preserving immutable set.
     */
    private static Set<String> ordered(final String... operators) {

        return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(operators)));
    }
}

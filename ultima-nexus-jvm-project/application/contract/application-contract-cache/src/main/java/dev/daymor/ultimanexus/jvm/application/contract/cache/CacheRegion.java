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

package dev.daymor.ultimanexus.jvm.application.contract.cache;

import java.util.Locale;
import java.util.Objects;

/**
 * Canonical cache region names the framework's codegen and runtime
 * agree on.
 *
 * <p>
 * Each generated entity owns a small fixed set of cache regions
 * carved out from a single user-supplied (or auto-derived) prefix:
 * </p>
 * <ul>
 * <li>{@link #byId(String)} — the primary by-identifier region, used
 * for {@code findById} and {@code existsById}.</li>
 * <li>{@link #findAll(String)} — the collection region, used for
 * unparameterised {@code findAll} results.</li>
 * <li>{@link #count(String)} — the count region, used for
 * unparameterised {@code count} results.</li>
 * <li>{@link #naturalId(String)} — the natural-id region, used when
 * the entity carries {@code @BusinessKey(cached = true)} and the
 * Hibernate processor emits {@code @NaturalIdCache}. Region name
 * follows Hibernate's convention with the {@code ##NaturalId}
 * suffix.</li>
 * <li>{@link #collection(String, String)} — the per-association
 * region used by Hibernate's collection cache. Region name follows
 * Hibernate's convention with the {@code .<field>} suffix.</li>
 * </ul>
 *
 * <p>
 * The prefix is the lower-snake-cased entity simple name unless the
 * user overrode it via {@code @Cached(regionPrefix = ...)}. Region
 * names are stable strings consumed by both Spring's
 * {@code CacheManager} ({@code cacheNames = ...}) and Hibernate's
 * {@code @org.hibernate.annotations.Cache(region = ...)} attribute,
 * so the same region identifier means the same data wherever the
 * framework reaches.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class CacheRegion {

    /** Suffix Hibernate appends to the natural-id region name. */
    public static final String NATURAL_ID_SUFFIX = "##NaturalId";

    /** Suffix the framework appends to the collection (findAll) region name. */
    public static final String FIND_ALL_SUFFIX = "-all";

    /** Suffix the framework appends to the count region name. */
    public static final String COUNT_SUFFIX = "-count";

    /** Suffix the framework appends to the exists-by-id region name. */
    public static final String EXISTS_SUFFIX = "-exists";

    private CacheRegion() {

        // Not instantiable
    }

    /**
     * Derives the canonical region prefix for the given entity simple
     * name. The simple name is lower-snake-cased so {@code Company}
     * becomes {@code company} and {@code OrderLine} becomes
     * {@code order_line}.
     *
     * @param  entitySimpleName the entity's simple class name, never
     *                          {@code null} or empty.
     * @return                  the derived region prefix.
     */
    public static String prefixFromEntityName(final String entitySimpleName) {

        Objects.requireNonNull(entitySimpleName, "entitySimpleName");

        if (entitySimpleName.isEmpty()) {

            throw new IllegalArgumentException("entitySimpleName must not be empty");
        }
        final StringBuilder builder = new StringBuilder(entitySimpleName.length() + 4);

        for (int i = 0; i < entitySimpleName.length(); i++) {

            final char character = entitySimpleName.charAt(i);

            if (Character.isUpperCase(character) && i > 0) {

                builder.append('_');
            }
            builder.append(Character.toLowerCase(character));
        }
        return builder.toString();
    }

    /**
     * Returns the by-id region name.
     *
     * @param  prefix the region prefix.
     * @return        the by-id region name.
     */
    public static String byId(final String prefix) {

        return require(prefix);
    }

    /**
     * Returns the collection ({@code findAll}) region name.
     *
     * @param  prefix the region prefix.
     * @return        the {@code findAll} region name.
     */
    public static String findAll(final String prefix) {

        return require(prefix) + FIND_ALL_SUFFIX;
    }

    /**
     * Returns the count region name.
     *
     * @param  prefix the region prefix.
     * @return        the count region name.
     */
    public static String count(final String prefix) {

        return require(prefix) + COUNT_SUFFIX;
    }

    /**
     * Returns the exists-by-id region name. Kept distinct from the
     * by-id region so the cached {@code boolean} existence flag never
     * collides with the cached entity under the shared identifier key.
     *
     * @param  prefix the region prefix.
     * @return        the exists-by-id region name.
     */
    public static String exists(final String prefix) {

        return require(prefix) + EXISTS_SUFFIX;
    }

    /**
     * Returns the natural-id region name following Hibernate's
     * {@code ##NaturalId} convention.
     *
     * @param  prefix the region prefix.
     * @return        the natural-id region name.
     */
    public static String naturalId(final String prefix) {

        return require(prefix) + NATURAL_ID_SUFFIX;
    }

    /**
     * Returns the collection-cache region name for a single
     * association field, following Hibernate's
     * {@code <prefix>.<field>} convention.
     *
     * @param  prefix    the region prefix.
     * @param  fieldName the association field's simple name, never
     *                   {@code null} or empty.
     * @return           the collection-cache region name.
     */
    public static String collection(final String prefix, final String fieldName) {

        Objects.requireNonNull(fieldName, "fieldName");

        if (fieldName.isEmpty()) {

            throw new IllegalArgumentException("fieldName must not be empty");
        }
        return require(prefix) + '.' + fieldName.toLowerCase(Locale.ROOT);
    }

    private static String require(final String prefix) {

        Objects.requireNonNull(prefix, "prefix");

        if (prefix.isEmpty()) {

            throw new IllegalArgumentException("prefix must not be empty");
        }
        return prefix;
    }
}

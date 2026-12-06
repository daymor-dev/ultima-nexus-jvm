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

package dev.daymor.ultimanexus.jvm.application.contract.ai;

import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * The documents of one tenant, or of none, whose metadata meets a conjunction
 * of conditions, used to search, list or count them.
 *
 * <p>
 * Values are compared as text: a number or a boolean is compared by its
 * string form. Every condition must hold for a document to match; the empty
 * filter matches every document of its tenant.
 * </p>
 *
 * <p>
 * A filter always names its tenant. A filter made with {@link #none()} or
 * {@link #of(Condition...)} matches only the documents stored without a
 * tenant; {@link #withTenant(String)} confines it to one tenant's documents.
 * No filter matches the documents of every tenant, so a filter that forgets
 * its tenant finds no tenant's documents rather than all of them.
 * </p>
 *
 * {@snippet :
 *
 * MetadataFilter stale = MetadataFilter.of(MetadataFilter.Condition.notEquals("textVersion", "7"));
 *
 * MetadataFilter tracks = MetadataFilter.of(MetadataFilter.Condition.equalTo("kind", "track"),
 *     MetadataFilter.Condition.exists("updatedAt"));
 *
 * MetadataFilter acmeTracks = tracks.withTenant("acme");
 * }
 *
 * @param  conditions the conditions that must all hold, never {@code null}.
 * @param  tenant     the tenant whose documents match, {@code null} for the documents stored without a tenant; never
 *                    blank.
 * @author            Malcolm Rozé
 * @see               VectorCatalogPort
 * @since             0.9.0
 */
public record MetadataFilter(List<Condition> conditions, @Nullable String tenant) {

    /**
     * Copies the conditions and checks the tenant.
     */
    public MetadataFilter {

        conditions = List.copyOf(conditions);
        VectorDocument.requireTenant(tenant);
    }

    /**
     * Creates a filter over the documents stored without a tenant.
     *
     * @param conditions the conditions that must all hold.
     */
    public MetadataFilter(final List<Condition> conditions) {

        this(conditions, null);
    }

    /**
     * The filter that matches every document stored without a tenant.
     *
     * @return the empty filter.
     */
    public static MetadataFilter none() {

        return new MetadataFilter(List.of());
    }

    /**
     * Returns this filter confined to one tenant's documents, or to the documents stored without a tenant.
     *
     * {@snippet :
     *
     * MetadataFilter mine = MetadataFilter.none().withTenant(tenantContext.requireTenantId());
     * }
     *
     * @param  scope                    the tenant, {@code null} for the documents stored without a tenant.
     * @return                          the confined filter.
     * @throws IllegalArgumentException when the tenant is blank.
     */
    public MetadataFilter withTenant(final @Nullable String scope) {

        return new MetadataFilter(conditions, scope);
    }

    /**
     * Builds a filter from conditions, over the documents stored without a tenant.
     *
     * @param  conditions the conditions that must all hold.
     * @return            the filter.
     */
    public static MetadataFilter of(final Condition... conditions) {

        return new MetadataFilter(List.of(conditions));
    }

    /** How a condition compares the metadata value of its key. */
    public enum Operator {

        /** The value of the key equals the given text. */
        EQUALS,

        /** The key is absent or its value differs from the given text. */
        NOT_EQUALS,

        /** The key is present. */
        EXISTS,

        /** The key is absent. */
        MISSING
    }

    /**
     * One condition on a metadata key.
     *
     * @param key      the top-level metadata key, never blank.
     * @param operator how the key is compared.
     * @param value    the text to compare with, required for {@code EQUALS} and {@code NOT_EQUALS}, otherwise
     *                 {@code null}.
     */
    public record Condition(String key, Operator operator, @Nullable String value) {

        /** The start of the operator diagnostics. */
        private static final String OPERATOR = "operator ";

        /**
         * Checks the shape of the condition.
         */
        public Condition {

            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(operator, "operator");

            if (key.isBlank()) {

                throw new IllegalArgumentException("key must not be blank");
            }

            final boolean needsValue = operator == Operator.EQUALS || operator == Operator.NOT_EQUALS;

            if (needsValue && value == null) {

                throw new IllegalArgumentException(OPERATOR + operator + " requires a value");
            }

            if (!needsValue && value != null) {

                throw new IllegalArgumentException(OPERATOR + operator + " takes no value");
            }
        }

        /**
         * The value of the key equals the text.
         *
         * @param  key   the metadata key.
         * @param  value the text.
         * @return       the condition.
         */
        public static Condition equalTo(final String key, final String value) {

            return new Condition(key, Operator.EQUALS, value);
        }

        /**
         * The key is absent or its value differs from the text.
         *
         * @param  key   the metadata key.
         * @param  value the text.
         * @return       the condition.
         */
        public static Condition notEquals(final String key, final String value) {

            return new Condition(key, Operator.NOT_EQUALS, value);
        }

        /**
         * The key is present.
         *
         * @param  key the metadata key.
         * @return     the condition.
         */
        public static Condition exists(final String key) {

            return new Condition(key, Operator.EXISTS, null);
        }

        /**
         * The key is absent.
         *
         * @param  key the metadata key.
         * @return     the condition.
         */
        public static Condition missing(final String key) {

            return new Condition(key, Operator.MISSING, null);
        }
    }
}

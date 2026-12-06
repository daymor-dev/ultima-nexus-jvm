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

package dev.daymor.ultimanexus.jvm.application.contract.featureflag;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * The subject a flag decision is made against.
 *
 * <p>
 * A flag is rarely a global on/off switch: the same flag is commonly on
 * for one tenant and off for another, or on for a slice of traffic
 * during a rollout. This record carries everything an evaluation needs
 * to answer "is this capability on <em>for this caller</em>" without the
 * core naming a transport, a security framework, or a flag vendor.
 * </p>
 *
 * <p>
 * The {@code targetingKey} is the stable identity a percentage rollout
 * buckets on. It MUST be derived from something durable about the
 * subject — a tenant id, a user id, an account id — and never from a
 * random value or a per-request token. Bucketing a random key would
 * re-roll the decision on every request, so a user in a 10% rollout
 * would see the feature flicker on and off between page loads instead
 * of belonging stably to the enabled slice.
 * </p>
 *
 * {@snippet :
 *
 * FlagContext context = FlagContext.forTenant("acme");
 *
 * FlagContext enriched
 *     = FlagContext.builder().targetingKey("user-42").tenant("acme").attribute("plan", "premium").build();
 * }
 *
 * @param  targetingKey the stable identity a percentage rollout buckets
 *                      on, or {@code null} when the subject has none.
 * @param  tenant       the tenant the decision is scoped to, or
 *                      {@code null} when the subject has none.
 * @param  attributes   the additional targeting attributes.
 * @author              Malcolm Rozé
 * @see                 FeatureFlagPort
 * @see                 FlagDecision
 * @since               0.9.0
 */
public record FlagContext(@Nullable String targetingKey, @Nullable String tenant, Map<String, String> attributes) {

    /** A context with no targeting key, tenant, or attributes — a global evaluation. */
    public static final FlagContext EMPTY = new FlagContext(null, null, Map.of());

    /**
     * Creates a context, defensively copying the attributes.
     *
     * <p>
     * Insertion order is preserved because a managed backend may render
     * the attributes into a request payload, and a stable order keeps
     * that payload — and therefore any response cache keyed on it —
     * deterministic across evaluations.
     * </p>
     *
     * @param targetingKey the stable identity a percentage rollout
     *                     buckets on, or {@code null}.
     * @param tenant       the tenant the decision is scoped to, or
     *                     {@code null}.
     * @param attributes   the additional targeting attributes.
     */
    public FlagContext {

        Objects.requireNonNull(attributes, "attributes");
        attributes = Collections.unmodifiableMap(new LinkedHashMap<>(attributes));
    }

    /**
     * Creates a context targeting a tenant, using the tenant as the
     * bucketing identity so a percentage rollout enables the feature for
     * whole tenants rather than for scattered requests within them.
     *
     * @param  tenant the tenant the decision is scoped to.
     * @return        the context.
     */
    public static FlagContext forTenant(final String tenant) {

        Objects.requireNonNull(tenant, "tenant");
        return new FlagContext(tenant, tenant, Map.of());
    }

    /**
     * Creates a context targeting one subject with no tenant scoping.
     *
     * @param  targetingKey the stable identity a percentage rollout
     *                      buckets on.
     * @return              the context.
     */
    public static FlagContext forKey(final String targetingKey) {

        Objects.requireNonNull(targetingKey, "targetingKey");
        return new FlagContext(targetingKey, null, Map.of());
    }

    /**
     * Returns the targeting key, or the tenant when no explicit key was
     * supplied, so a tenant-scoped evaluation still buckets stably.
     *
     * @return the effective bucketing identity, or empty when neither is
     *         present.
     */
    public Optional<String> effectiveTargetingKey() {

        if (targetingKey == null) {

            return Optional.ofNullable(tenant);
        }
        return Optional.of(targetingKey);
    }

    /**
     * Returns the value of a targeting attribute.
     *
     * @param  name the attribute name.
     * @return      the attribute value, or empty when absent.
     */
    public Optional<String> attribute(final String name) {

        return Optional.ofNullable(attributes.get(name));
    }

    /**
     * Creates a builder for a context that needs attributes.
     *
     * @return a new builder.
     */
    public static Builder builder() {

        return new Builder();
    }

    /**
     * Accumulates the parts of a {@link FlagContext}.
     *
     * {@snippet :
     *
     * FlagContext context
     *     = FlagContext.builder().targetingKey("user-42").tenant("acme").attribute("plan", "premium").build();
     * }
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public static final class Builder {

        /** The accumulated targeting attributes, in insertion order. */
        private final Map<String, String> attributes = new LinkedHashMap<>();

        /** The stable identity a percentage rollout buckets on. */
        private @Nullable String key;

        /** The tenant the decision is scoped to. */
        private @Nullable String tenantId;

        private Builder() {

            // Instantiated through FlagContext.builder()
        }

        /**
         * Sets the stable identity a percentage rollout buckets on.
         *
         * @param  targeting the targeting key.
         * @return           this builder.
         */
        public Builder targetingKey(final @Nullable String targeting) {

            this.key = targeting;
            return this;
        }

        /**
         * Sets the tenant the decision is scoped to.
         *
         * @param  owner the tenant identifier.
         * @return       this builder.
         */
        public Builder tenant(final @Nullable String owner) {

            this.tenantId = owner;
            return this;
        }

        /**
         * Adds a targeting attribute.
         *
         * @param  name  the attribute name.
         * @param  value the attribute value.
         * @return       this builder.
         */
        public Builder attribute(final String name, final String value) {

            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(value, "value");
            attributes.put(name, value);
            return this;
        }

        /**
         * Builds the context.
         *
         * @return the context.
         */
        public FlagContext build() {

            return new FlagContext(key, tenantId, attributes);
        }
    }
}

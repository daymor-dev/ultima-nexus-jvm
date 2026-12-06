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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.history;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryStrategy;

/**
 * Which entity types keep an audit trail, and how each records a
 * revision.
 *
 * <p>
 * The framework's write bridge sees every committed change in the
 * application, but only the entities that asked for a trail may append
 * one. This registry is what answers that question at runtime: the
 * generated configuration contributes one entry per audited entity, and
 * an entity absent from it is simply not audited, so an application that
 * audits nothing pays nothing beyond a map lookup per write.
 * </p>
 *
 * {@snippet :
 * AuditedEntityRegistry registry = AuditedEntityRegistry.of(Map.of("Order", HistoryStrategy.SNAPSHOT));
 *
 * if (registry.isAudited("Order")) {
 *
 *     record(registry.strategyOf("Order"));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryStrategy
 * @since  0.9.0
 */
public final class AuditedEntityRegistry {

    /** The audited entity simple name to its recording strategy. */
    private final Map<String, HistoryStrategy> strategies;

    /**
     * Creates a registry over the given audited entities.
     *
     * @param strategies the audited entity simple name to its recording
     *                   strategy, never {@code null}.
     */
    private AuditedEntityRegistry(final Map<String, HistoryStrategy> strategies) {

        this.strategies = Collections.unmodifiableMap(new LinkedHashMap<>(strategies));
    }

    /**
     * Creates a registry over the given audited entities.
     *
     * @param  strategies the audited entity simple name to its recording
     *                    strategy.
     * @return            the registry.
     */
    public static AuditedEntityRegistry of(final Map<String, HistoryStrategy> strategies) {

        Objects.requireNonNull(strategies, "strategies");
        return new AuditedEntityRegistry(strategies);
    }

    /**
     * Creates an empty registry — the shape of an application that
     * audits no entity.
     *
     * @return the empty registry.
     */
    public static AuditedEntityRegistry empty() {

        return new AuditedEntityRegistry(Map.of());
    }

    /**
     * Returns whether the named entity keeps an audit trail.
     *
     * @param  entityType the entity's simple name.
     * @return            {@code true} when the entity is audited.
     */
    public boolean isAudited(final String entityType) {

        return strategies.containsKey(entityType);
    }

    /**
     * Returns how the named entity records a revision.
     *
     * @param  entityType the entity's simple name.
     * @return            the recording strategy, or {@code null} when
     *                    the entity is not audited.
     */
    @Nullable
    public HistoryStrategy strategyOf(final String entityType) {

        return strategies.get(entityType);
    }
}

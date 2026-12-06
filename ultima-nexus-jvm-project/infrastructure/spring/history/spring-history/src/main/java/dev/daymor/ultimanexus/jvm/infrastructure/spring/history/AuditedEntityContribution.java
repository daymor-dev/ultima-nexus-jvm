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

import java.util.Map;

import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryStrategy;

/**
 * SPI implemented by code-generated beans — one per {@code @History}
 * entity — contributing that entity to the global
 * {@link AuditedEntityRegistry}.
 *
 * <p>
 * The registry collects every contribution bean on the application
 * context at startup and merges them into a single immutable lookup, so
 * adding {@code @History} to an entity needs no central list to be edited
 * and no configuration property to be set. A hand-written contribution
 * sits alongside the generated ones, which is how a hand-rolled entity
 * outside the generated stack joins the audit trail.
 * </p>
 *
 * {@snippet :
 *
 * public final class OrderAuditedEntityContribution implements AuditedEntityContribution {
 *
 *     @Override
 *     public Map<String, HistoryStrategy> contribute() {
 *
 *         return Map.of("Order", HistoryStrategy.SNAPSHOT);
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    AuditedEntityRegistry
 * @see    HistoryStrategy
 * @since  0.9.0
 */
public interface AuditedEntityContribution {

    /**
     * Returns this contribution's audited entity to recording strategy
     * map.
     *
     * <p>
     * Consumed once at startup and defensively copied by the registry,
     * so a caller may return a mutable map without affecting registry
     * consistency.
     * </p>
     *
     * @return the contribution map, never {@code null}.
     */
    Map<String, HistoryStrategy> contribute();

    /**
     * Returns the type carrying each audited entity's field
     * restrictions, so a restricted field is masked or hidden in the
     * trail exactly as it is on the entity.
     *
     * <p>
     * Defaults to no mapping, which is right for an entity that
     * restricts no field: its revisions are disclosed in full to any
     * caller entitled to read the trail at all.
     * </p>
     *
     * @return the audited entity to restricted-field-carrying type map,
     *         never {@code null}.
     */
    default Map<String, Class<?>> restrictedTypes() {

        return Map.of();
    }
}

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

package dev.daymor.ultimanexus.jvm.application.contract.privacy;

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;

/**
 * What an erasure did to one entity's rows.
 *
 * <p>
 * An erasure report carries one of these per entity it reached. It names
 * the entity, how many of its rows were affected, and which strategy was
 * applied — the same request can legitimately apply different strategies to
 * different entities, because a crypto-shred only reaches encrypted fields
 * and the rest still has to be anonymized or deleted.
 * </p>
 *
 * {@snippet :
 * ErasedEntity erased = ErasedEntity.of("Order", 3, ErasureStrategy.ANONYMIZE);
 *
 * log.info("erased {} rows of {} by {}", erased.rowCount(), erased.entityType(), erased.strategy());
 * }
 *
 * @param  entityType the simple name of the entity erased, never
 *                    {@code null} or blank.
 * @param  rowCount   how many rows were affected, never negative.
 * @param  strategy   the strategy applied to this entity, never
 *                    {@code null}.
 * @author            Malcolm Rozé
 * @see               ErasureReport
 * @see               ErasureStrategy
 * @since             0.9.0
 */
public record ErasedEntity(String entityType, long rowCount, ErasureStrategy strategy) {

    /**
     * Creates an erased-entity entry, rejecting a {@code null} or blank
     * entity type, a negative row count, or a {@code null} strategy.
     *
     * @param entityType the erased entity's simple name.
     * @param rowCount   how many rows were affected.
     * @param strategy   the strategy applied.
     */
    public ErasedEntity {

        Objects.requireNonNull(entityType, "entityType");
        Objects.requireNonNull(strategy, "strategy");

        if (entityType.isBlank()) {

            throw new IllegalArgumentException("entityType must not be blank");
        }

        if (rowCount < 0) {

            throw new IllegalArgumentException("rowCount must not be negative");
        }
    }

    /**
     * Creates an erased-entity entry.
     *
     * @param  entityType the erased entity's simple name.
     * @param  rowCount   how many rows were affected.
     * @param  strategy   the strategy applied.
     * @return            the entry.
     */
    public static ErasedEntity of(final String entityType, final long rowCount, final ErasureStrategy strategy) {

        return new ErasedEntity(entityType, rowCount, strategy);
    }
}

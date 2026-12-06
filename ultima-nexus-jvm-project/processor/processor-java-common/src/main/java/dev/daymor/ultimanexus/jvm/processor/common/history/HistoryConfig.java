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

package dev.daymor.ultimanexus.jvm.processor.common.history;

import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.annotation.HistoryStrategy;

/**
 * The neutral reading of an entity's {@code @History} annotation.
 *
 * <p>
 * Records whether the entity keeps an audit trail, how much of it each
 * revision holds, and whether the trail is published over HTTP. The
 * generators consult it to decide what to emit: an audited entity always
 * contributes itself to the runtime registry so its revisions are
 * recorded, while the history controller is emitted only when the trail
 * is also exposed.
 * </p>
 *
 * {@snippet :
 * HistoryConfig config = HistoryConfigResolver.resolve(typeElement);
 *
 * if (config.exposed()) {
 *
 *     // emit the history controller
 * }
 * }
 *
 * @param  enabled   whether the entity keeps an audit trail.
 * @param  strategy  how much of the entity each revision records.
 * @param  exposed   whether the generated read endpoints are published —
 *                   never {@code true} unless the entity is audited.
 * @param  readRoles the roles that may read the trail; empty follows the entity's read roles.
 * @author           Malcolm Rozé
 * @see              HistoryConfigResolver
 * @since            0.9.0
 */
public record HistoryConfig(boolean enabled, HistoryStrategy strategy, boolean exposed, List<String> readRoles) {

    /**
     * Creates a configuration, rejecting a {@code null} strategy.
     *
     * @param enabled   whether the entity keeps an audit trail.
     * @param strategy  the recording strategy.
     * @param exposed   whether the read endpoints are published.
     * @param readRoles the roles that may read the trail, empty to follow the entity's read roles.
     */
    public HistoryConfig {

        Objects.requireNonNull(strategy, "strategy");
        readRoles = List.copyOf(readRoles);
    }

    /**
     * The configuration of an entity that keeps no audit trail — the
     * reading of a type carrying no {@code @History}.
     *
     * @return the disabled configuration.
     */
    public static HistoryConfig disabled() {

        return new HistoryConfig(false, HistoryStrategy.SNAPSHOT, false, List.of());
    }
}

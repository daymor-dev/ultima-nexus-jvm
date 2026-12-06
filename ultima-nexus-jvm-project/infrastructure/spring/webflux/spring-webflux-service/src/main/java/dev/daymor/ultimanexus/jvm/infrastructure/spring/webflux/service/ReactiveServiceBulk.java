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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;

/**
 * What every reactive bulk service mixin shares: the transaction strategy a request that names none runs under.
 *
 * <p>
 * Held in one interface so a service implementing several bulk mixins inherits a single default instead of
 * several unrelated ones; a generated service overrides it when {@code @Bulk(defaultStrategy = ...)} asks for
 * another.
 * </p>
 *
 * {@snippet :
 *
 * BulkStrategy strategy = service.defaultBulkStrategy();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface ReactiveServiceBulk {

    /**
     * Returns the default transaction strategy for this entity. The default is {@link BulkStrategy#PARTIAL}.
     *
     * @return the default strategy; never {@code null}.
     */
    default BulkStrategy defaultBulkStrategy() {

        return BulkStrategy.PARTIAL;
    }
}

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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;

/**
 * Resolves the {@link BulkStrategy} a body-driven bulk request
 * runs under.
 *
 * <p>
 * {@code Prefer: handling=strict} (or a {@code strictHandling}
 * body field) means "any per-item failure rejects the whole
 * request" — which is exactly {@link BulkStrategy#ALL_OR_NOTHING},
 * so a strict request always runs under that strategy regardless
 * of its {@code strategyOverride()} or the entity's configured
 * default. Otherwise the request's {@code strategyOverride()} wins
 * when present, falling back to {@code defaultStrategy}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    BulkStrategy
 * @see    BulkRequest
 * @since  0.9.0
 */
public final class BulkStrategyResolver {

    /** Not instantiable — static helper only. */
    private BulkStrategyResolver() {

        // Not instantiable
    }

    /**
     * Returns {@link BulkStrategy#ALL_OR_NOTHING} when
     * {@code request.strict()}, otherwise
     * {@code request.strategyOverride()} when it is
     * non-{@code null}, otherwise {@code defaultStrategy}.
     *
     * @param  request         the parsed bulk request; never
     *                         {@code null}.
     * @param  defaultStrategy the entity's configured default;
     *                         never {@code null}.
     * @return                 the effective strategy; never
     *                         {@code null}.
     */
    public static BulkStrategy resolve(final BulkRequest<?> request, final BulkStrategy defaultStrategy) {

        if (request.strict()) {

            return BulkStrategy.ALL_OR_NOTHING;
        }
        final BulkStrategy override = request.strategyOverride();

        if (override != null) {

            return override;
        }
        return defaultStrategy;
    }
}

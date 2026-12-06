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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.util.LinkedHashSet;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Mutable accumulator of cross-entity aggregates collected by
 * {@link ApplicationProcessor} during the inner-entity iteration:
 * the set of distinct API versions declared via {@code @ApiMeta}
 * (drives the generated {@code GroupedOpenApiConfig} from
 * {@link GroupedOpenApiEmitter}) and whether any entity carries
 * {@code @Secured} (drives the warn-on-missing-{@code @ApiSecurity}
 * diagnostic).
 *
 * <p>
 * The aggregator is local to {@code processApplication(...)}; it
 * is not shared across processing rounds.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class InnerTypeAggregates {

    /** Distinct API major versions declared by inner entities (insertion-order preserved). */
    private final Set<Integer> distinctVersions = new LinkedHashSet<>();

    /** Whether any inner entity carries {@code @Secured}. */
    private boolean securedAny;

    /**
     * Records the entity's contribution: its declared API version
     * (always; defaults to {@code 1} when {@code @ApiMeta} is
     * absent) and whether it carries {@code @Secured}.
     *
     * @param metadata the resolved entity metadata.
     */
    void record(final EntityMetadata metadata) {

        distinctVersions.add(metadata.apiMeta().versioning().version());

        if (metadata.dtoContext().securityConfig().enabled()) {

            securedAny = true;
        }
    }

    /**
     * Returns the distinct API versions seen across the
     * application's entities. The returned set is mutable; callers
     * should not modify it.
     *
     * @return the distinct versions.
     */
    Set<Integer> versions() {

        return distinctVersions;
    }

    /**
     * Returns {@code true} when any entity carries {@code @Secured}.
     *
     * @return the secured-any flag.
     */
    boolean anySecured() {

        return securedAny;
    }
}

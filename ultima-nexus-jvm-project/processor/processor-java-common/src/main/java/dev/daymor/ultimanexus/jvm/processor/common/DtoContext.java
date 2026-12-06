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

package dev.daymor.ultimanexus.jvm.processor.common;

import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

/**
 * Bundles the resolved per-entity computed-from-annotations
 * context — the behavioural {@link DtoConfig} (mode,
 * user-supplied class hatches, validation groups), the cosmetic
 * {@link DtoNamingConfig} (suffixes and sub-packages), the
 * per-entity {@link SecurityConfig} resolved from
 * {@code @Secured} and its {@code @RestrictedField}-bearing
 * record components, the per-entity {@link ObservedConfig}
 * resolved from {@code @Observed}, the per-entity
 * {@link LoggedConfig} resolved from {@code @Logged}, the
 * per-entity {@link CachedConfig} resolved from {@code @Cached}, and
 * the per-entity {@link EventsConfig} resolved from {@code @Events}.
 *
 * <p>
 * Carried as a single {@link EntityMetadata} component so every
 * generator reads DTO topology, naming, per-entity security,
 * observability, logging, caching, and events from one reachable
 * place rather than re-resolving the source annotations.
 * </p>
 *
 * {@snippet :
 *
 * DtoContext defaults = DtoContext.DEFAULT;
 *
 * DtoContext custom = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
 *     ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(), EventsConfig.disabled());
 * }
 *
 * @param  dtoConfig      the behavioural DTO configuration
 * @param  naming         the cosmetic naming configuration
 * @param  securityConfig the resolved per-entity security
 *                        configuration ({@link SecurityConfig#disabled()}
 *                        when {@code @Secured} is absent)
 * @param  observedConfig the resolved per-entity observability
 *                        configuration ({@link ObservedConfig#disabled()}
 *                        when {@code @Observed} is absent)
 * @param  loggedConfig   the resolved per-entity logging
 *                        configuration ({@link LoggedConfig#disabled()}
 *                        when {@code @Logged} is absent)
 * @param  cachedConfig   the resolved per-entity caching
 *                        configuration ({@link CachedConfig#disabled()}
 *                        when {@code @Cached} is absent)
 * @param  eventsConfig   the resolved per-entity event
 *                        configuration ({@link EventsConfig#disabled()}
 *                        when {@code @Events} is absent)
 * @author                Malcolm Rozé
 * @see                   DtoConfig
 * @see                   DtoNamingConfig
 * @see                   SecurityConfig
 * @see                   ObservedConfig
 * @see                   LoggedConfig
 * @see                   CachedConfig
 * @see                   EventsConfig
 * @since                 0.9.0
 */
public record DtoContext(
    DtoConfig dtoConfig, DtoNamingConfig naming, SecurityConfig securityConfig, ObservedConfig observedConfig,
    LoggedConfig loggedConfig, CachedConfig cachedConfig, EventsConfig eventsConfig) {

    /**
     * Default context — every field at its inert default. Returned
     * when none of {@code @GenerateDto}, {@code @DtoNaming},
     * {@code @Secured}, {@code @Observed}, {@code @Logged},
     * {@code @Cached}, or {@code @Events} is present.
     */
    public static final DtoContext DEFAULT
        = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
            ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(), EventsConfig.disabled());

    /**
     * Returns the topology mode.
     *
     * @return the DTO mode
     */
    public DtoConfig.Mode mode() {

        return dtoConfig.mode();
    }

    /**
     * Returns the configured request-body validation groups, per write
     * operation.
     *
     * @return the validation groups (never {@code null})
     */
    public ValidationGroupsConfig validationGroups() {

        return dtoConfig.validationGroups();
    }
}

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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.Map;

/**
 * SPI implemented by code-generated beans (one per
 * {@code @Secured(fieldAccess = true)} entity) that contributes its
 * DTOs' {@code @RestrictedField} metadata to the global
 * {@link RestrictedFieldRegistry}.
 *
 * <p>
 * The default {@link RestrictedFieldRegistry} implementation
 * collects every {@code RestrictedFieldRegistryContribution} bean
 * on the application context at startup and merges their
 * contributions into a single immutable lookup. Applications can
 * add hand-written contributions alongside the generated ones —
 * useful for hand-rolled DTOs that still need to participate in
 * the framework's field-level authorisation.
 * </p>
 *
 * {@snippet :
 *
 * public final class EmployeeRestrictedFieldRegistryContribution implements RestrictedFieldRegistryContribution {
 *
 *     @Override
 *     public Map<Class<?>, Map<String, RuntimeRestrictedFieldConfig>> contribute() {
 *
 *         return Map.of(EmployeeResponse.class,
 *             Map.of("taxId", new RuntimeRestrictedFieldConfig(Set.of("ADMIN"), true, true, MaskStrategy.LAST_FOUR)));
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    RestrictedFieldRegistry
 * @see    RuntimeRestrictedFieldConfig
 * @since  0.9.0
 */
@FunctionalInterface
public interface RestrictedFieldRegistryContribution {

    /**
     * Returns this contribution's DTO → field → config map.
     *
     * <p>
     * The returned map is consumed once at startup; subsequent
     * mutations are ignored. Defensively copied by the registry
     * implementation, so callers may return mutable maps without
     * impacting registry consistency.
     * </p>
     *
     * @return the contribution map
     */
    Map<Class<?>, Map<String, RuntimeRestrictedFieldConfig>> contribute();
}

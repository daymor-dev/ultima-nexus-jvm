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

package dev.daymor.ultimanexus.jvm.example.spring.crud.annotation;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CompositeKey;
import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;

/**
 * Multi-tenant configuration with a composite key.
 * Escape hatch for multi-tenancy or legacy DB integration
 * — prefer surrogate keys (UUIDv7, TSID) in new designs.
 *
 * {@snippet :
 * // Generates TenantConfigId (@Embeddable key) and
 * // TenantConfigEntity (@EmbeddedId, no surrogate ID)
 * }
 *
 * @param  tenantId  the tenant identifier
 * @param  configKey the configuration key
 * @param  value     the configuration value
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateEntity
public record TenantConfig(@CompositeKey String tenantId, @CompositeKey String configKey, @Nullable String value) {}

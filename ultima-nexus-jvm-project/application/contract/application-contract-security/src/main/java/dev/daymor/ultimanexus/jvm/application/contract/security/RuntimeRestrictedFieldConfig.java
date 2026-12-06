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

import java.util.Objects;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;

/**
 * Runtime mirror of the compile-time {@code RestrictedFieldConfig}
 * exposed to serializer adapters and authorisation policies.
 *
 * <p>
 * Carries the four {@link dev.daymor.ultimanexus.jvm.annotation.RestrictedField}
 * attributes verbatim — the role set the field is gated on, the
 * read / write gate flags, and the masking strategy applied to
 * unauthorized reads. Populated at startup by the framework's
 * generated registry contribution beans (one per
 * {@code @Secured(fieldAccess = true)} entity).
 * </p>
 *
 * {@snippet :
 *
 * RuntimeRestrictedFieldConfig config
 *     = new RuntimeRestrictedFieldConfig(Set.of("ADMIN"), true, true, MaskStrategy.LAST_FOUR);
 *
 * if (config.onRead()) {
 *
 *     // consult the FieldAuthorizer for the principal's read access
 * }
 * }
 *
 * @param  roles   the role names that may see / write this field
 * @param  onRead  {@code true} to apply the mask on response DTOs
 * @param  onWrite {@code true} to reject writes from unauthorized
 *                 principals with HTTP 403
 * @param  mask    the masking strategy applied to unauthorized
 *                 reads — fires only when {@link #onRead()} is
 *                 {@code true}
 * @author         Malcolm Rozé
 * @see            RestrictedFieldRegistry
 * @see            dev.daymor.ultimanexus.jvm.annotation.RestrictedField
 * @since          0.9.0
 */
public record RuntimeRestrictedFieldConfig(Set<String> roles, boolean onRead, boolean onWrite, MaskStrategy mask) {

    /**
     * Canonical constructor performing null-validation and
     * defensively copying the role set.
     *
     * @param roles   the role names
     * @param onRead  whether the restriction applies on read
     * @param onWrite whether the restriction applies on write
     * @param mask    the masking strategy
     */
    public RuntimeRestrictedFieldConfig {

        Objects.requireNonNull(roles, "roles");
        Objects.requireNonNull(mask, "mask");
        roles = Set.copyOf(roles);
    }
}

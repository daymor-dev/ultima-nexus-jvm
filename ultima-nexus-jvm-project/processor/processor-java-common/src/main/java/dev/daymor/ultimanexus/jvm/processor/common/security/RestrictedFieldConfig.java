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

package dev.daymor.ultimanexus.jvm.processor.common.security;

import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;

/**
 * Resolved per-field authorization and masking configuration
 * extracted from {@code @RestrictedField} on a record component or
 * field.
 *
 * <p>
 * Carries the four annotation attributes verbatim — the role list
 * the field is gated on, the read / write gate flags, and the
 * masking strategy applied to unauthorized reads.
 * </p>
 *
 * <p>
 * {@code @RestrictedField} on a field is silent unless the
 * enclosing type carries {@code @Secured(fieldAccess = true)};
 * the resolver emits a compile-time warning when it detects the
 * mismatch.
 * </p>
 *
 * {@snippet :
 *
 * RestrictedFieldConfig config = new RestrictedFieldConfig(List.of("ADMIN"), true, true, MaskStrategy.LAST_FOUR);
 *
 * if (config.onRead()) {
 *
 *     // emit @AfterMapping mask hook on the response mapper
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
 * @see            dev.daymor.ultimanexus.jvm.annotation.RestrictedField
 * @see            MaskStrategy
 * @since          0.9.0
 */
public record RestrictedFieldConfig(List<String> roles, boolean onRead, boolean onWrite, MaskStrategy mask) {

    /**
     * Canonical constructor performing null-validation and
     * defensively copying the role list.
     *
     * @param roles   the role names
     * @param onRead  whether the restriction applies on read
     * @param onWrite whether the restriction applies on write
     * @param mask    the masking strategy
     */
    public RestrictedFieldConfig {

        Objects.requireNonNull(roles, "roles");
        Objects.requireNonNull(mask, "mask");
        roles = List.copyOf(roles);
    }
}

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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;

/**
 * Resolved per-entity security configuration extracted from
 * {@code @Secured} and its {@code @RestrictedField}-bearing
 * record components.
 *
 * <p>
 * Captures the seven knobs the annotation surface exposes:
 * </p>
 * <ul>
 * <li>{@link #enabled()} — {@code true} when {@code @Secured} is
 * present on the source type. When {@code false} the codegen
 * weave short-circuits and emits no {@code @PreAuthorize};</li>
 * <li>{@link #roleMatrix()} — the three per-category role lists;</li>
 * <li>{@link #preAuth()} — the six per-operation SpEL slots that
 * override the role mapping;</li>
 * <li>{@link #fieldAccess()} — whether the field-level
 * authorization is wired into the generated mappers;</li>
 * <li>{@link #csrfMode()} — the CSRF protection mode for the
 * generated controllers;</li>
 * <li>{@link #cors()} — the per-entity CORS overlay configuration;</li>
 * <li>{@link #restrictedFields()} — the resolved
 * {@code @RestrictedField} configuration keyed by component name;
 * preserves source order via {@code LinkedHashMap}.</li>
 * </ul>
 *
 * <p>
 * Returned as {@link #disabled()} when the source type carries no
 * {@code @Secured}; the codegen weave consults {@link #enabled()}
 * as its first check and emits nothing for un-secured entities.
 * </p>
 *
 * {@snippet :
 *
 * SecurityConfig none = SecurityConfig.disabled();
 *
 * SecurityConfig bare = SecurityConfig.bare();
 *
 * if (securityConfig.enabled()) {
 *
 *     // emit @PreAuthorize on every generated operation handler
 * }
 * }
 *
 * @param  enabled          {@code true} when {@code @Secured} is
 *                          present — codegen weaves the
 *                          authorization stack
 * @param  roleMatrix       the per-category role lists
 * @param  preAuth          the per-operation SpEL overrides
 * @param  fieldAccess      whether field-level authorization is
 *                          enabled
 * @param  csrfMode         the CSRF protection mode
 * @param  cors             the per-entity CORS overlay
 *                          configuration
 * @param  restrictedFields the resolved {@code @RestrictedField}
 *                          configuration keyed by component name
 *                          (insertion order preserved)
 * @author                  Malcolm Rozé
 * @see                     dev.daymor.ultimanexus.jvm.annotation.Secured
 * @see                     dev.daymor.ultimanexus.jvm.annotation.RestrictedField
 * @since                   0.9.0
 */
public record SecurityConfig(
    boolean enabled, SecurityRoleMatrix roleMatrix, SecurityPreAuthConfig preAuth, boolean fieldAccess,
    CsrfMode csrfMode, SecurityCorsConfig cors, Map<String, RestrictedFieldConfig> restrictedFields) {

    /** Shared disabled configuration returned by {@link #disabled()}. */
    private static final SecurityConfig DISABLED = new SecurityConfig(false, SecurityRoleMatrix.empty(),
        SecurityPreAuthConfig.none(), false, CsrfMode.DISABLED, SecurityCorsConfig.inherit(), Map.of());

    /** Shared bare-{@code @Secured} configuration returned by {@link #bare()}. */
    private static final SecurityConfig BARE = new SecurityConfig(true, SecurityRoleMatrix.empty(),
        SecurityPreAuthConfig.none(), false, CsrfMode.DISABLED, SecurityCorsConfig.inherit(), Map.of());

    /**
     * Canonical constructor performing null-validation and
     * defensively copying the restricted-field map while
     * preserving its insertion order.
     *
     * @param enabled          whether security codegen is enabled
     * @param roleMatrix       the per-category role lists
     * @param preAuth          the per-operation SpEL overrides
     * @param fieldAccess      whether field-level authorization is
     *                         enabled
     * @param csrfMode         the CSRF protection mode
     * @param cors             the per-entity CORS overlay
     * @param restrictedFields the per-component restricted-field
     *                         configuration
     */
    public SecurityConfig {

        Objects.requireNonNull(roleMatrix, "roleMatrix");
        Objects.requireNonNull(preAuth, "preAuth");
        Objects.requireNonNull(csrfMode, "csrfMode");
        Objects.requireNonNull(cors, "cors");
        Objects.requireNonNull(restrictedFields, "restrictedFields");
        restrictedFields = Collections.unmodifiableMap(new LinkedHashMap<>(restrictedFields));
    }

    /**
     * Returns the disabled configuration. The codegen weave
     * consults this as its first check and emits no
     * {@code @PreAuthorize} for un-secured entities.
     *
     * @return the shared disabled configuration
     */
    public static SecurityConfig disabled() {

        return DISABLED;
    }

    /**
     * Returns the bare-{@code @Secured} configuration — security
     * codegen is enabled, every role list is empty, every SpEL
     * slot is empty, field access is off, CSRF is disabled, and
     * CORS inherits from the runtime configuration.
     *
     * <p>
     * The codegen weave falls back to
     * {@code @PreAuthorize("isAuthenticated()")} on every
     * operation.
     * </p>
     *
     * @return the shared bare configuration
     */
    public static SecurityConfig bare() {

        return BARE;
    }
}

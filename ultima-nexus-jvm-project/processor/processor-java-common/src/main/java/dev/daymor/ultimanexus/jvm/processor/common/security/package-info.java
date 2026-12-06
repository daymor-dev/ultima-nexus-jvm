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

/**
 * Vendor-neutral resolution of the {@code @Secured} +
 * {@code @RestrictedField} annotation surface into generation-time
 * configuration records consumed by the code generators that emit
 * the method-security weave on generated controllers and the
 * field-level authorization hook on generated mappers.
 *
 * <p>
 * Resolved records:
 * </p>
 * <ul>
 * <li>{@link dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig}
 * — the top-level per-entity configuration;</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix}
 * — the three per-category role lists;</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig}
 * — the six per-operation SpEL overrides;</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig}
 * — the per-entity CORS overlay;</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.processor.common.security.RestrictedFieldConfig}
 * — one record per {@code @RestrictedField}-annotated component,
 * keyed by component name in source order.</li>
 * </ul>
 *
 * <p>
 * Cross-attribute validation surfaces compile-time errors for
 * the {@code allowCredentials = true} + {@code origins = {"*"}}
 * pairing forbidden by the CORS specification and Spring 7
 * runtime; compile-time warnings flag stray
 * {@code @RestrictedField} usages that would otherwise be silent
 * (the annotation only takes effect when the enclosing type
 * carries {@code @Secured(fieldAccess = true)}).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.security;

import org.jspecify.annotations.NullMarked;

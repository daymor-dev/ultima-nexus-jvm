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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Opt-in authorization for a generated CRUD entity's controllers.
 *
 * <p>
 * Presence of {@code @Secured} on the spec record (or class)
 * switches every generated operation handler from "no security
 * weave" to "carries
 * {@code @org.springframework.security.access.prepost.PreAuthorize}".
 * The bare annotation
 * ({@code @Secured} with no attributes set) emits
 * {@code @PreAuthorize("isAuthenticated()")} on every operation —
 * authentication required, no role constraint. The typical second
 * step is role mapping
 * ({@code @Secured(readRoles = "USER", writeRoles = "ADMIN")});
 * the third step is per-operation SpEL via {@link #preAuthorize()}.
 * </p>
 *
 * <p>
 * Operations are grouped into three categories that the
 * role-attribute mapping addresses uniformly:
 * </p>
 * <ul>
 * <li><b>read</b> — {@code findById}, {@code findAll},
 * {@code findAllFiltered}, {@code existsById}, {@code count},
 * {@code countFiltered}, {@code aggregateFiltered},
 * {@code findAllProjected}, {@code findByIdProjected},
 * on-the-fly {@code ?fields=}, sub-resource reads.</li>
 * <li><b>write</b> — {@code save}, {@code updateById},
 * {@code patchById}, every bulk save / update / patch variant,
 * every filtered update / patch, {@code link}, {@code unlink},
 * sub-resource writes.</li>
 * <li><b>delete</b> — {@code deleteById}, {@code deleteAllById},
 * {@code deleteFiltered}.</li>
 * </ul>
 *
 * <p>
 * {@link #preAuthorize()} overrides the role-based mapping on a
 * per-operation basis: a non-empty SpEL slot is emitted verbatim,
 * any empty slot falls back to the role mapping (which itself
 * falls back to {@code isAuthenticated()} when no role attribute
 * is set). The {@link #deleteRoles()} attribute falls back to
 * {@link #writeRoles()} when empty.
 * </p>
 *
 * <p>
 * <b>Composes with the rest of the framework</b>: the HATEOAS
 * wrap suppresses {@code _links.edit} / {@code _links.delete}
 * when the principal lacks the matching role; the bulk envelope
 * surfaces a single 403 ProblemDetail when authorization fails at
 * the controller boundary; conditional requests
 * ({@code If-Match} / {@code If-None-Match}) and validation run
 * <em>after</em> the {@code @PreAuthorize} check, so an
 * unauthorized request never reads the entity nor parses the
 * body.
 * </p>
 *
 * <p>
 * <b>Field-level authorization</b> opts in via
 * {@link #fieldAccess()}; combine with
 * {@link RestrictedField} on individual fields for per-field
 * read / write authorization and value masking.
 * </p>
 *
 * {@snippet :
 * // Bare: authenticated only, no role check.
 * @GenerateStack
 * @Secured
 * public record Public(@Nullable UUID id, String body) {}
 *
 * // Role mapping per category.
 * @GenerateStack
 * @Secured(readRoles = "USER", writeRoles = "ADMIN", deleteRoles = "OPS")
 * public record Order(@Nullable UUID id, BigDecimal total) {}
 *
 * // Per-operation SpEL override with tenant-aware save.
 * @GenerateStack
 * @Secured(
 *     readRoles = "USER",
 *     preAuthorize = @PreAuth(save = "hasRole('ADMIN') and #body.tenantId == authentication.principal.tenantId"))
 * public record Document(@Nullable UUID id, UUID tenantId, String name) {}
 *
 * // Field-level authorization for an Employee.salary.
 * @GenerateStack
 * @Secured(readRoles = "USER", fieldAccess = true)
 * public record Employee(
 *     @Nullable UUID id, String name,
 *     @RestrictedField(roles = "ADMIN", mask = MaskStrategy.LAST_FOUR) String salary) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    PreAuth
 * @see    Cors
 * @see    CsrfMode
 * @see    RestrictedField
 * @since  0.9.0
 */
@Target({
    ElementType.TYPE, ElementType.ANNOTATION_TYPE
})
@Retention(RetentionPolicy.CLASS)
public @interface Secured {

    /**
     * Roles allowed to perform read operations.
     *
     * <p>
     * Emitted as {@code @PreAuthorize("hasAnyRole('R1','R2')")}
     * on every read operation handler. Empty falls back to
     * {@code isAuthenticated()} when no per-operation SpEL is
     * supplied for the operation.
     * </p>
     *
     * @return the role names, or empty for authenticated-only
     */
    String[] readRoles() default {};

    /**
     * Roles allowed to perform write operations.
     *
     * <p>
     * Emitted as {@code @PreAuthorize("hasAnyRole('R1','R2')")}
     * on every write operation handler. Empty falls back to
     * {@code isAuthenticated()} when no per-operation SpEL is
     * supplied for the operation.
     * </p>
     *
     * @return the role names, or empty for authenticated-only
     */
    String[] writeRoles() default {};

    /**
     * Roles allowed to perform delete operations.
     *
     * <p>
     * Falls back to {@link #writeRoles()} when empty. Set
     * explicitly to grant a separate role for deletion (e.g.
     * an audit-only deletion-allowed role).
     * </p>
     *
     * @return the role names, or empty to inherit from
     *         {@link #writeRoles()}
     */
    String[] deleteRoles() default {};

    /**
     * Per-operation SpEL overrides. A non-empty slot overrides
     * the role-based mapping for that operation; an empty slot
     * falls back to the role mapping.
     *
     * @return the per-operation SpEL bundle
     */
    PreAuth preAuthorize() default @PreAuth;

    /**
     * Whether to enable field-level access control for the
     * entity's generated DTOs. Required to be {@code true} for
     * {@link RestrictedField} annotations on the entity's fields
     * to take effect.
     *
     * @return {@code true} to wire the field authorizer into the
     *         generated mappers
     */
    boolean fieldAccess() default false;

    /**
     * CSRF protection mode for the entity's controllers.
     *
     * <p>
     * Defaults to {@link CsrfMode#DISABLED} — the right choice
     * for stateless JWT resource servers. See {@link CsrfMode}
     * for the cookie / header alternatives.
     * </p>
     *
     * @return the CSRF mode
     */
    CsrfMode csrf() default CsrfMode.DISABLED;

    /**
     * Per-entity Cross-Origin Resource Sharing opt-in.
     *
     * <p>
     * Leave at default to inherit the application-wide CORS
     * configuration from the {@code ultima-nexus.cors.*} runtime
     * properties. Set any attribute on {@link Cors} to overlay a
     * per-entity policy on this controller's routes.
     * </p>
     *
     * @return the CORS configuration
     */
    Cors cors() default @Cors;
}

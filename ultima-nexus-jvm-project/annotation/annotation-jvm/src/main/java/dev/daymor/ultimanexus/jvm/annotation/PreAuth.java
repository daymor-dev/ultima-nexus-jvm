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

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Per-operation SpEL overrides nested inside {@link Secured}.
 *
 * <p>
 * Each attribute carries a Spring Expression Language string that
 * the generated controller emits verbatim as
 * {@code @org.springframework.security.access.prepost.PreAuthorize}
 * on the matching operation. An empty attribute means
 * "fall back to the role-based mapping from
 * {@link Secured#readRoles()} / {@link Secured#writeRoles()} /
 * {@link Secured#deleteRoles()}", which itself falls back to
 * {@code isAuthenticated()} on a bare {@code @Secured}.
 * </p>
 *
 * <p>
 * The slot names correspond to the canonical single-row CRUD
 * operations. Bulk variants ({@code saveAll}, {@code updateAll},
 * {@code patchAll}, {@code deleteAllById},
 * {@code update_filtered}, {@code patch_filtered},
 * {@code delete_filtered}) inherit the matching single-row slot:
 * a {@code save = "..."} expression applies to {@code saveAll} as
 * well; a {@code deleteById = "..."} expression applies to
 * {@code deleteAllById} and {@code deleteFiltered}. The model is
 * "one policy per business intent", not "one policy per HTTP
 * method".
 * </p>
 *
 * <p>
 * SpEL expressions have access to the standard Spring Security
 * context (e.g. {@code authentication.name},
 * {@code principal.tenantId}, {@code hasRole('ADMIN')}) and the
 * controller method's request body bound as {@code #body} or
 * the path identifier as {@code #id} (the names of the generated
 * handler's parameters, identical on every single-resource write
 * handler). {@code #request}, the spelling earlier versions
 * documented, is deprecated: the generator rewrites it to
 * {@code #body}. The framework does not
 * extend the SpEL evaluator — every expression that compiles
 * against Spring Security 7's standard
 * {@code MethodSecurityExpressionRoot} compiles against this
 * framework's emission.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Secured(
 *     readRoles = "USER",
 *     preAuthorize = @PreAuth(
 *         save = "hasRole('ADMIN') and #body.tenantId == authentication.principal.tenantId",
 *         deleteById = "hasRole('ADMIN') and @tenantOwnershipChecker.owns(#id, authentication)"))
 * public record Order(@Nullable UUID id, BigDecimal total, UUID tenantId) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Secured#preAuthorize()
 * @since  0.9.0
 */
@Target({})
@Retention(RetentionPolicy.CLASS)
public @interface PreAuth {

    /**
     * SpEL applied to the {@code findById} operation. Empty falls
     * back to the {@link Secured#readRoles()} mapping.
     *
     * @return the SpEL string, or empty for the role-based default
     */
    String findById() default "";

    /**
     * SpEL applied to every find-all variant
     * ({@code findAll}, {@code findAllFiltered},
     * {@code findAllProjected}, on-the-fly {@code ?fields=}).
     * Empty falls back to the {@link Secured#readRoles()} mapping.
     *
     * @return the SpEL string, or empty for the role-based default
     */
    String findAll() default "";

    /**
     * SpEL applied to every save variant ({@code save},
     * {@code saveAll}). Empty falls back to the
     * {@link Secured#writeRoles()} mapping.
     *
     * @return the SpEL string, or empty for the role-based default
     */
    String save() default "";

    /**
     * SpEL applied to every update variant ({@code updateById},
     * {@code updateAll}, {@code updateFiltered}). Empty falls
     * back to the {@link Secured#writeRoles()} mapping.
     *
     * @return the SpEL string, or empty for the role-based default
     */
    String updateById() default "";

    /**
     * SpEL applied to every patch variant ({@code patchById},
     * {@code patchAll}, {@code patchFiltered}). Empty falls back
     * to the {@link Secured#writeRoles()} mapping.
     *
     * @return the SpEL string, or empty for the role-based default
     */
    String patchById() default "";

    /**
     * SpEL applied to every delete variant ({@code deleteById},
     * {@code deleteAllById}, {@code deleteFiltered}). Empty falls
     * back to the {@link Secured#deleteRoles()} mapping (which
     * itself falls back to {@link Secured#writeRoles()}).
     *
     * @return the SpEL string, or empty for the role-based default
     */
    String deleteById() default "";
}

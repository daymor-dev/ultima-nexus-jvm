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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheControlSpec;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Compile-time validator that rejects the dangerous combination of
 * {@code @Cached} with a per-principal SpEL expression in any
 * {@code @PreAuth} slot.
 *
 * <p>
 * When the generated service caches a method result keyed by the
 * inbound arguments and the authorisation policy depends on the
 * current principal (for example {@code @PreAuth(findById =
 * "@security.canRead(authentication, #id)")}), the cache returns
 * the same value across every principal: principal A loads the
 * entity, principal B asks for the same id and gets the cached
 * answer without the authorisation check running again. The cache
 * silently leaks data the user is not authorised to see.
 * </p>
 *
 * <p>
 * The validator inspects every non-empty slot of
 * {@link SecurityPreAuthConfig} for any of the SpEL tokens that
 * reference the current authentication:
 * </p>
 * <ul>
 * <li>{@code authentication} — Spring Security's
 * {@code MethodSecurityExpressionRoot} variable</li>
 * <li>{@code principal} — same root, principal-only shortcut</li>
 * <li>{@code #root.authentication} / {@code #root.principal} —
 * explicit root references</li>
 * <li>{@code @security} — the conventional name of the
 * application-supplied permission-evaluator bean Spring Security's
 * SpEL parser exposes via {@code @<beanName>}</li>
 * </ul>
 *
 * <p>
 * When a match is found, the validator emits a
 * an error pinned at the user-annotated source
 * type explaining the leak and the three remediation paths: drop
 * {@code @Cached}, drop the per-principal SpEL (use role-based
 * {@code readRoles} / {@code writeRoles} instead), or turn the service
 * tier off ({@code @Cached(service = CacheTier.OFF)}) so no value is
 * cached in front of the check. A per-tenant key would not help: two
 * principals of one tenant still differ.
 * </p>
 *
 * <p>
 * Rows that belong to a caller ({@code @OwnedBy}) or are confined to a tenant ({@code @TenantScoped}) are cached
 * safely by the generated service: it asks the persistence layer, which applies the owner scope and the tenant
 * confinement, whether the caller may read the row on every by-id read, and serves only the payload from the cache.
 * What no cache can make safe is a {@code public} HTTP {@code Cache-Control} for them, which is refused: a shared
 * cache (CDN, reverse proxy) keys a reply by its URL alone and keeps serving it until it expires, so it would hand
 * one caller's or tenant's reply to the next and keep serving it after the row's owner, grant or tenant changed.
 * </p>
 *
 * <p>
 * Pure role checks ({@code hasRole(...)},
 * {@code hasAnyRole(...)}, {@code permitAll()},
 * {@code isAuthenticated()}) and SpEL referencing only the inbound
 * method arguments (for example
 * {@code "#body.tenantId == 42"}) are safe and silently
 * accepted — the cache key already varies by those parameters.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.annotation.Cached
 * @see    SecurityPreAuthConfig
 * @since  0.9.0
 */
public final class CachePrincipalLeakValidator {

    /** SpEL tokens that bind to the current principal — any one of these in a slot triggers the diagnostic. */
    private static final List<String> PRINCIPAL_TOKENS
        = List.of("authentication", "principal", "#root.authentication", "#root.principal", "@security");

    /** The diagnostic message body — kept off the constructor for SpotBugs / line-length compliance. */
    private static final String ERROR_TEMPLATE
        = "@Cached cannot be combined with @PreAuth SpEL that references the current principal "
            + "(found token '%s' in the '%s' slot). The cache is principal-agnostic — a value loaded for one "
            + "principal would be served unchecked to every other principal, leaking authorised data. "
            + "Pick one of: (1) drop @Cached on this entity, (2) drop the per-principal SpEL and use role-only "
            + "@Secured(readRoles=...,writeRoles=...) instead, or (3) declare @Cached(service = CacheTier.OFF), "
            + "which caches no value in front of the check, so it runs on every call.";

    /** The diagnostic for a public HTTP cache on rows owned by a caller. */
    private static final String OWNED_PUBLIC_SCOPE_ERROR
        = "@Cached(httpCacheControl = PUBLIC) cannot be combined with @OwnedBy: the rows of an owned entity "
            + "differ by caller, and a public Cache-Control lets a shared cache (CDN, reverse proxy) store "
            + "one caller's reply and serve it to the next. Use the default (AUTO resolves to private for an "
            + "owned entity), PRIVATE or NO_STORE.";

    /** The diagnostic for a public HTTP cache on rows confined to a tenant. */
    private static final String TENANT_PUBLIC_SCOPE_ERROR
        = "@Cached(httpCacheControl = PUBLIC) cannot be combined with @TenantScoped: the rows differ by tenant "
            + "while a shared cache (CDN, reverse proxy) keys a reply by its URL alone, so it would store one "
            + "tenant's reply and serve it to the next tenant asking for the same URL. Use the default (AUTO "
            + "resolves to private for a tenant-scoped entity), PRIVATE or NO_STORE.";

    private CachePrincipalLeakValidator() {

        // Not instantiable
    }

    /**
     * Emits an error diagnostic when {@code @Cached} would be applied
     * to the generated service AND any {@code @PreAuth} slot
     * references the current principal.
     *
     * <p>
     * No-op when caching is off, when the security config has no
     * per-operation SpEL, or when every per-operation SpEL is
     * principal-free.
     * </p>
     *
     * @param cachedConfig   the resolved {@code @Cached} configuration
     * @param securityConfig the resolved {@code @Secured} configuration
     * @param origin         the user-annotated declaration — diagnostic
     *                       anchor for the reported error.
     * @param environment    the environment the error is reported through
     */
    static void validate(
        final CachedConfig cachedConfig, final SecurityConfig securityConfig, final SourceElement origin,
        final SourceEnvironment environment) {

        if (!cachedConfig.emitsServiceAnnotations()) {

            return;
        }
        final SecurityPreAuthConfig preAuth = securityConfig.preAuth();

        if (!preAuth.hasAnyExpression()) {

            return;
        }
        reportFirstOffender(preAuth, origin, environment);
    }

    /**
     * Runs every cache-safety check of one entity whose metadata is already resolved, for a front end that
     * resolves the metadata before validating it (the Kotlin symbol processor and the application emitter).
     *
     * {@snippet :
     *
     * CachePrincipalLeakValidator.validateEntity(metadata, type, environment);
     * }
     *
     * @param metadata    the resolved entity metadata
     * @param origin      the user-annotated declaration - diagnostic anchor
     * @param environment the environment the errors are reported through
     */
    public static void validateEntity(
        final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        validateAll(metadata.dtoContext().cachedConfig(), metadata.dtoContext().securityConfig(), metadata.owned(),
            metadata.tenantScoped(), origin, environment);
    }

    /**
     * Runs every cache-safety check of one entity: the service tier against a per-principal expression, and the HTTP
     * scope against rows that belong to a caller and rows confined to a tenant.
     *
     * @param cachedConfig   the resolved {@code @Cached} configuration
     * @param securityConfig the resolved {@code @Secured} configuration
     * @param ownedRows      whether the entity declares {@code @OwnedBy}
     * @param tenantScoped   whether the entity declares {@code @TenantScoped}
     * @param origin         the user-annotated declaration - diagnostic anchor
     * @param environment    the environment the errors are reported through
     */
    static void validateAll(
        final CachedConfig cachedConfig, final SecurityConfig securityConfig, final boolean ownedRows,
        final boolean tenantScoped, final SourceElement origin, final SourceEnvironment environment) {

        validate(cachedConfig, securityConfig, origin, environment);
        validateSharedScope(cachedConfig, ownedRows, origin, environment);
        validateTenantSharedScope(cachedConfig, tenantScoped, origin, environment);
    }

    /**
     * Emits an error diagnostic when an entity whose rows are confined to a tenant asks for a {@code public} HTTP
     * cache.
     *
     * @param cachedConfig the resolved {@code @Cached} configuration
     * @param tenantScoped whether the entity declares {@code @TenantScoped}
     * @param origin       the user-annotated declaration - diagnostic anchor
     * @param environment  the environment the error is reported through
     */
    static void validateTenantSharedScope(
        final CachedConfig cachedConfig, final boolean tenantScoped, final SourceElement origin,
        final SourceEnvironment environment) {

        if (CacheControlSpec.sharesRequestScopedRows(cachedConfig, tenantScoped)) {

            environment.error(TENANT_PUBLIC_SCOPE_ERROR, origin);
        }
    }

    /**
     * Emits an error diagnostic when an entity whose rows belong to a caller asks for a {@code public} HTTP cache.
     *
     * <p>
     * The rows of an {@code @OwnedBy} entity differ by caller, and a {@code public} reply may be stored by a shared
     * cache and handed to the next caller. This holds on both stacks, and whether or not a service-tier cache is
     * also emitted, because the header is independent of it.
     * </p>
     *
     * @param cachedConfig the resolved {@code @Cached} configuration
     * @param ownedRows    whether the entity declares {@code @OwnedBy}
     * @param origin       the user-annotated declaration - diagnostic anchor
     * @param environment  the environment the error is reported through
     */
    static void validateSharedScope(
        final CachedConfig cachedConfig, final boolean ownedRows, final SourceElement origin,
        final SourceEnvironment environment) {

        if (CacheControlSpec.sharesRequestScopedRows(cachedConfig, ownedRows)) {

            environment.error(OWNED_PUBLIC_SCOPE_ERROR, origin);
        }
    }

    // PMD reads the compiler-diagnostic error(..) call below as an unguarded logger call.
    @SuppressWarnings("PMD.GuardLogStatement")
    private static void reportFirstOffender(
        final SecurityPreAuthConfig preAuth, final SourceElement origin, final SourceEnvironment environment) {

        final String findByIdToken = findPrincipalToken(preAuth.findById());

        if (findByIdToken != null) {

            environment.error(ERROR_TEMPLATE.formatted(findByIdToken, "findById"), origin);
            return;
        }
        final String findAllToken = findPrincipalToken(preAuth.findAll());

        if (findAllToken != null) {

            environment.error(ERROR_TEMPLATE.formatted(findAllToken, "findAll"), origin);
            return;
        }
        reportWriteOffender(preAuth, origin, environment);
    }

    // PMD reads the compiler-diagnostic error(..) call below as an unguarded logger call.
    @SuppressWarnings("PMD.GuardLogStatement")
    private static void reportWriteOffender(
        final SecurityPreAuthConfig preAuth, final SourceElement origin, final SourceEnvironment environment) {

        final String saveToken = findPrincipalToken(preAuth.save());

        if (saveToken != null) {

            environment.error(ERROR_TEMPLATE.formatted(saveToken, "save"), origin);
            return;
        }
        final String updateToken = findPrincipalToken(preAuth.updateById());

        if (updateToken != null) {

            environment.error(ERROR_TEMPLATE.formatted(updateToken, "updateById"), origin);
            return;
        }
        final String patchToken = findPrincipalToken(preAuth.patchById());

        if (patchToken != null) {

            environment.error(ERROR_TEMPLATE.formatted(patchToken, "patchById"), origin);
            return;
        }
        final String deleteToken = findPrincipalToken(preAuth.deleteById());

        if (deleteToken != null) {

            environment.error(ERROR_TEMPLATE.formatted(deleteToken, "deleteById"), origin);
        }
    }

    /**
     * Returns the first matching token in {@code expression} from
     * {@link #PRINCIPAL_TOKENS}, or {@code null} when none matches.
     *
     * @param  expression the SpEL slot value to inspect.
     * @return            the matching token, or {@code null} when the
     *                    expression is principal-free.
     */
    private static String findPrincipalToken(final String expression) {

        if (expression.isEmpty()) {

            return null;
        }

        for (final String token: PRINCIPAL_TOKENS) {

            if (containsAsToken(expression, token)) {

                return token;
            }
        }
        return null;
    }

    /**
     * Returns {@code true} when {@code expression} contains
     * {@code token} as a SpEL identifier — not as a substring of an
     * unrelated word. For example {@code "principal"} matches
     * {@code "#root.principal"} and {@code "principal.id"} but NOT
     * {@code "principalRoleName"} or {@code "isMainPrincipal()"}.
     * {@code @}-prefixed bean-reference tokens (e.g.
     * {@code @security}) are matched with the same trailing-boundary
     * check so {@code @securityElsewhere} does not match.
     *
     * @param  expression the SpEL slot value.
     * @param  token      the identifier to look for.
     * @return            {@code true} when present as a token.
     */
    private static boolean containsAsToken(final String expression, final String token) {

        int from = 0;

        while (true) {

            final int hit = expression.indexOf(token, from);

            if (hit < 0) {

                return false;
            }

            if (isLeadingBoundary(expression, hit, token) && isBoundary(expression, hit + token.length())) {

                return true;
            }
            from = hit + 1;
        }
    }

    /**
     * The leading boundary check skips the start-anchor test when
     * the token itself starts with a SpEL prefix character
     * ({@code @}, {@code #}) — those are valid expression starters
     * and never appear mid-identifier.
     *
     * @param  expression the SpEL slot value.
     * @param  hit        the index of the candidate match.
     * @param  token      the identifier being matched.
     * @return            {@code true} when the match starts on a SpEL
     *                    identifier boundary.
     */
    private static boolean isLeadingBoundary(final String expression, final int hit, final String token) {

        final char first = token.charAt(0);

        if (first == '@' || first == '#') {

            return true;
        }
        return isBoundary(expression, hit - 1);
    }

    /**
     * Returns whether {@code expression[index]} is a SpEL identifier
     * boundary — either out of bounds or a non-identifier character.
     *
     * @param  expression the SpEL slot value.
     * @param  index      the candidate boundary position.
     * @return            {@code true} when the position breaks
     *                    identifier-character continuity.
     */
    private static boolean isBoundary(final String expression, final int index) {

        if (index < 0 || index >= expression.length()) {

            return true;
        }
        final char character = expression.charAt(index);
        return !Character.isLetterOrDigit(character) && character != '_';
    }
}

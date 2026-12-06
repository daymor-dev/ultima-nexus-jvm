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

package dev.daymor.ultimanexus.jvm.processor.common.caching;

import java.time.Duration;
import java.time.format.DateTimeParseException;

import dev.daymor.ultimanexus.jvm.annotation.HttpCachePolicy;

/**
 * Resolved per-entity HTTP {@code Cache-Control} emission plan.
 *
 * <p>
 * Computed once per generated controller at codegen time from
 * {@link CachedConfig#httpCachePolicy()} + {@link CachedConfig#ttl()}
 * + the entity's security posture (whether {@code @Secured} is also
 * present). Drives whether the generated read endpoints emit a
 * positive {@code Cache-Control} header (with {@link #maxAgeSeconds()}
 * and {@link #scope()}), suppress caching via
 * {@code Cache-Control: no-store}, or skip the header entirely
 * (when the entity does not opt into HTTP caching).
 * </p>
 *
 * <p>
 * The {@link #enabled()} flag is the codegen gate: when {@code false},
 * the output-adapter emitter falls through to the unchanged
 * {@code ResponseEntity.ok(body)} path. When {@code true}, the
 * emitter consults {@link #suppressCaching()} to pick between the
 * positive-cache and {@code no-store} helper variants.
 * </p>
 *
 * @param  enabled         whether the controller emits any HTTP
 *                         cache-control header for this entity's
 *                         read endpoints. {@code false} when the
 *                         entity is not cached.
 * @param  maxAgeSeconds   the {@code max-age} directive value in
 *                         seconds, derived from {@code Cached.ttl()}
 *                         (or the framework default of 600 seconds
 *                         when unset / unparseable).
 * @param  scope           {@code "public"} or {@code "private"} —
 *                         selected by {@link HttpCachePolicy} or
 *                         auto-derived from the entity's
 *                         {@code @Secured} posture.
 * @param  suppressCaching {@code true} when the policy is
 *                         {@link HttpCachePolicy#NO_STORE} — emit
 *                         {@code Cache-Control: no-store} instead of
 *                         a positive header.
 * @author                 Malcolm Rozé
 * @see                    HttpCachePolicy
 * @see                    CachedConfig
 * @since                  0.9.0
 */
public record CacheControlSpec(boolean enabled, long maxAgeSeconds, String scope, boolean suppressCaching) {

    /** Public scope literal — emits {@code Cache-Control: public, max-age=<n>}. */
    public static final String SCOPE_PUBLIC = "public";

    /** Private scope literal — emits {@code Cache-Control: private, max-age=<n>}. */
    public static final String SCOPE_PRIVATE = "private";

    /**
     * Framework default TTL when {@link CachedConfig#ttl()} is empty.
     * Aligns with {@code ultima-nexus.cache.default-ttl} runtime
     * default of {@code 10m}; the HTTP {@code max-age} is resolved
     * at codegen time so this default applies when the annotation
     * leaves {@code ttl()} blank.
     */
    public static final long DEFAULT_TTL_SECONDS = 600L;

    /** Shared "disabled" instance for entities without HTTP caching. */
    private static final CacheControlSpec DISABLED = new CacheControlSpec(false, 0L, SCOPE_PUBLIC, false);

    /** Hours in a day, used to convert {@code Nd} TTL suffixes to ISO-8601 {@code PTnH}. */
    private static final long HOURS_PER_DAY = 24L;

    /**
     * Returns the shared disabled spec — used when the entity is not
     * cached or when the cache-emission gate is otherwise off.
     *
     * @return the shared disabled spec.
     */
    public static CacheControlSpec disabled() {

        return DISABLED;
    }

    /**
     * Resolves the HTTP cache-control emission plan for an entity
     * carrying {@code @Cached}.
     *
     * <p>
     * Skips emission entirely when
     * {@code cached.emitsServiceAnnotations()} is {@code false} (no
     * service-tier cache → no HTTP header). Otherwise selects the
     * scope from {@link HttpCachePolicy} (AUTO → derives from
     * {@code securedPresent}: secured → {@code private}, un-secured
     * → {@code public}; PUBLIC / PRIVATE / NO_STORE → fixed) and
     * derives {@code max-age} from {@code Cached.ttl()} via
     * {@link Duration#parse(CharSequence)} (with the Spring
     * convenience-suffix shortcuts: bare seconds and {@code 10m} /
     * {@code 1h} / {@code 30s}). Falls back to
     * {@link #DEFAULT_TTL_SECONDS} when the TTL is empty or
     * unparseable.
     * </p>
     *
     * @param  cached         the resolved per-entity cached config.
     * @param  securedPresent whether the entity also carries
     *                        {@code @Secured} (drives the
     *                        {@link HttpCachePolicy#AUTO} scope
     *                        decision).
     * @return                the resolved spec, never {@code null}.
     */
    public static CacheControlSpec resolve(final CachedConfig cached, final boolean securedPresent) {

        if (!cached.emitsServiceAnnotations()) {

            return disabled();
        }
        return plan(cached, securedPresent);
    }

    /**
     * Resolves the HTTP cache-control emission plan of an entity on the blocking stack.
     *
     * <p>
     * The header follows the service tier ({@link #resolve}), except for an entity whose rows the persistence
     * layer narrows to the current request, to the caller ({@code @OwnedBy}) or to the tenant
     * ({@code @TenantScoped}): the service tier is never generated for it (a cache above that narrowing would serve
     * one caller's or tenant's row to another), so its header follows {@code @Cached} alone, always scoped
     * {@code private}, as on the reactive stack ({@link #resolveHeaderOnly}).
     * </p>
     *
     * {@snippet :
     *
     * CacheControlSpec spec
     *     = CacheControlSpec.resolveBlocking(cached, secured || owned || tenantScoped, owned || tenantScoped);
     * }
     *
     * @param  cached            the resolved per-entity cached config.
     * @param  callerScoped      whether the entity's replies differ by caller or tenant: it is secured, owned or
     *                           tenant-scoped. Drives the {@link HttpCachePolicy#AUTO} scope.
     * @param  requestScopedRows whether the persistence layer narrows the entity's rows to the caller or the
     *                           tenant.
     * @return                   the resolved spec, never {@code null}.
     */
    public static CacheControlSpec resolveBlocking(
        final CachedConfig cached, final boolean callerScoped, final boolean requestScopedRows) {

        if (requestScopedRows) {

            return resolveHeaderOnly(cached, true);
        }
        return resolve(cached, callerScoped);
    }

    /**
     * Resolves the HTTP cache-control emission plan of an entity whose service-tier cache cannot apply, which is
     * every entity on the reactive stack.
     *
     * <p>
     * A reactive service returns a publisher, so Spring's cache abstraction has nothing to store and the service
     * tier is refused for such an entity. The response header does not depend on it: this plan is enabled
     * whenever the entity carries {@code @Cached}, and the scope is derived exactly as {@link #resolve} does it.
     * </p>
     *
     * @param  cached       the resolved per-entity cached config.
     * @param  callerScoped whether the entity's replies differ by caller: it is secured or its rows belong to a
     *                      caller ({@code @OwnedBy}). Drives the {@link HttpCachePolicy#AUTO} scope.
     * @return              the resolved spec, never {@code null}.
     */
    public static CacheControlSpec resolveHeaderOnly(final CachedConfig cached, final boolean callerScoped) {

        if (!cached.enabled()) {

            return disabled();
        }
        return plan(cached, callerScoped);
    }

    /**
     * Tells whether an explicit {@link HttpCachePolicy#PUBLIC} would let a shared cache keep rows that differ per
     * request.
     *
     * <p>
     * The rows of an {@code @OwnedBy} entity differ by caller and those of a {@code @TenantScoped} entity by
     * tenant, while a shared cache keys a reply by its URL, so a {@code public} reply would hand one caller's or
     * tenant's rows to the next. The processor refuses the combination, on both stacks.
     * </p>
     *
     * @param  cached            the resolved per-entity cached config.
     * @param  requestScopedRows whether the entity's rows are narrowed to the caller or the tenant.
     * @return                   {@code true} when the entity is cached with a {@code PUBLIC} policy and its rows
     *                           are request-scoped.
     */
    public static boolean sharesRequestScopedRows(final CachedConfig cached, final boolean requestScopedRows) {

        return cached.enabled() && requestScopedRows && cached.httpCachePolicy() == HttpCachePolicy.PUBLIC;
    }

    private static CacheControlSpec plan(final CachedConfig cached, final boolean securedPresent) {

        final HttpCachePolicy policy = cached.httpCachePolicy();
        final long maxAge = parseTtl(cached.ttl());

        return switch (policy) {

            case NO_STORE -> new CacheControlSpec(true, maxAge, SCOPE_PUBLIC, true);
            case PUBLIC -> new CacheControlSpec(true, maxAge, SCOPE_PUBLIC, false);
            case PRIVATE -> new CacheControlSpec(true, maxAge, SCOPE_PRIVATE, false);
            case AUTO -> {

                final String autoScope;

                if (securedPresent) {

                    autoScope = SCOPE_PRIVATE;
                } else {

                    autoScope = SCOPE_PUBLIC;
                }
                yield new CacheControlSpec(true, maxAge, autoScope, false);
            }
        };
    }

    /**
     * Returns the enum-constant name (uppercase {@code "PUBLIC"} or
     * {@code "PRIVATE"}) the codegen emits as a {@code $L} literal
     * substituting into a {@code ConditionalRequestSupport.CacheScope}
     * reference.
     *
     * @return the enum-constant name matching the resolved scope.
     */
    public String scopeConstantName() {

        if (SCOPE_PUBLIC.equals(scope)) {

            return "PUBLIC";
        }
        return "PRIVATE";
    }

    private static long parseTtl(final String ttl) {

        if (ttl == null || ttl.isBlank()) {

            return DEFAULT_TTL_SECONDS;
        }
        final String normalised = normaliseSpringDuration(ttl.trim());

        try {

            return Duration.parse(normalised).toSeconds();
        } catch (final DateTimeParseException ignored) {

            return DEFAULT_TTL_SECONDS;
        }
    }

    private static String normaliseSpringDuration(final String raw) {

        if (raw.startsWith("PT") || raw.startsWith("pt")) {

            return raw;
        }
        final int length = raw.length();
        final char suffix = raw.charAt(length - 1);

        if (Character.isDigit(suffix)) {

            return "PT" + raw + "S";
        }
        final String prefix = raw.substring(0, length - 1);

        return switch (Character.toLowerCase(suffix)) {

            case 's' -> "PT" + prefix + "S";
            case 'm' -> "PT" + prefix + "M";
            case 'h' -> "PT" + prefix + "H";
            case 'd' -> "PT" + (Long.parseLong(prefix) * HOURS_PER_DAY) + "H";
            default -> raw;
        };
    }
}

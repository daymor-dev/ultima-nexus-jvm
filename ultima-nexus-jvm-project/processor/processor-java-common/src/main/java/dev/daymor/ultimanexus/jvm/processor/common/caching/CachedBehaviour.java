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

import dev.daymor.ultimanexus.jvm.annotation.HttpCachePolicy;

/**
 * Resolved per-entity Spring L3 cache behaviour flags.
 *
 * <p>
 * Sub-record carrying the scalar behaviour knobs the parent
 * {@link CachedConfig} would otherwise breach the framework's
 * seven-record-component cap to hold. These flags drive Spring's
 * {@code @Cacheable} attribute emission directly:
 * {@link #stampedeProtection()} controls
 * {@code @Cacheable(sync = true)} on the by-id annotation,
 * {@link #cacheNulls()} controls whether
 * {@code unless = "#result == null"} is emitted on every
 * {@code @Cacheable}, and {@link #httpCachePolicy()} controls the
 * {@code Cache-Control} header the generated controllers emit on
 * read responses.
 * </p>
 *
 * @param  stampedeProtection whether to emit
 *                            {@code @Cacheable(sync = true)} on the
 *                            by-id annotation (cache-stampede
 *                            protection: at most one concurrent loader
 *                            per missing key).
 * @param  cacheNulls         whether to cache {@code null} method
 *                            results ({@code true}) or suppress them
 *                            with {@code unless = "#result == null"}
 *                            ({@code false}).
 * @param  httpCachePolicy    the HTTP {@code Cache-Control} policy
 *                            applied to read endpoints
 *                            ({@code findById}, no-arg
 *                            {@code findAll()} / {@code count()}).
 *                            Defaults to {@link HttpCachePolicy#AUTO}
 *                            — picks {@code private} when the entity
 *                            also carries {@code @Secured},
 *                            {@code public} otherwise.
 * @author                    Malcolm Rozé
 * @see                       CachedConfig
 * @since                     0.9.0
 */
public record CachedBehaviour(boolean stampedeProtection, boolean cacheNulls, HttpCachePolicy httpCachePolicy) {

    /** Shared "framework defaults" instance — stampede protection on, nulls cached, AUTO HTTP policy. */
    private static final CachedBehaviour DEFAULTS = new CachedBehaviour(true, true, HttpCachePolicy.AUTO);

    /** Shared "behaviour irrelevant" instance used by {@link CachedConfig#disabled()}. */
    private static final CachedBehaviour DISABLED = new CachedBehaviour(false, true, HttpCachePolicy.AUTO);

    /**
     * Returns the shared framework-defaults instance produced when
     * {@code @Cached} is present with none of
     * {@code stampedeProtection}, {@code cacheNulls}, or
     * {@code httpCacheControl} explicitly overridden.
     *
     * @return the shared defaults instance.
     */
    public static CachedBehaviour defaults() {

        return DEFAULTS;
    }

    /**
     * Returns the shared "behaviour irrelevant" instance used when
     * {@code @Cached} is absent — stampede protection off (no
     * emission anyway), nulls cached by convention, AUTO HTTP
     * policy (irrelevant because controllers do not emit
     * Cache-Control when the entity is not cached).
     *
     * @return the shared disabled instance.
     */
    public static CachedBehaviour disabled() {

        return DISABLED;
    }
}

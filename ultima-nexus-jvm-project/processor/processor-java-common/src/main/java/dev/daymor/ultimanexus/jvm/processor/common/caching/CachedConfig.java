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

import dev.daymor.ultimanexus.jvm.annotation.CacheTier;
import dev.daymor.ultimanexus.jvm.annotation.HttpCachePolicy;

/**
 * Resolved per-entity caching configuration read from the
 * {@code @Cached} annotation.
 *
 * <p>
 * Drives whether the framework emits the JPA L2
 * {@code @org.hibernate.annotations.Cache} annotation on the
 * generated entity (the {@link #jpaEnabled()} tier), Spring's L3
 * {@code @Cacheable} / {@code @CacheEvict} / {@code @CachePut}
 * annotations on the generated service methods (the
 * {@link #serviceEnabled()} tier, narrowed per-operation by
 * {@link #operations()}), and the framework's runtime cache-key /
 * region naming. Returns {@link #disabled()} when no
 * {@code @Cached} annotation is present on the source type — every
 * cache annotation emission is then skipped.
 * </p>
 *
 * <p>
 * The {@link #ttl()} string is the raw annotation value (empty when
 * the user left it at default — the auto-config then falls through
 * to {@code ultima-nexus.cache.default-ttl}). The
 * {@link #regionPrefix()} is the raw annotation value (empty for
 * auto-derived from the entity name). The
 * {@link #behaviour()} bundle carries the scalar
 * {@code stampedeProtection} / {@code cacheNulls} flags so the
 * record stays within the framework's seven-component cap.
 * </p>
 *
 * {@snippet :
 *
 * CachedConfig config = CachedConfigResolver.resolve(typeElement);
 *
 * if (config.enabled() && config.serviceEnabled() && config.operations().findById()) {
 *
 *     // emit @Cacheable on the generated findById method
 * }
 * }
 *
 * @param  enabled        whether {@code @Cached} is present on the
 *                        source entity. When {@code false} every
 *                        other field is meaningless and no cache
 *                        annotation is emitted.
 * @param  ttl            the raw {@code ttl} annotation value;
 *                        empty when the user did not set it.
 * @param  regionPrefix   the raw {@code regionPrefix} annotation
 *                        value; empty when the user did not set it
 *                        and the framework should derive the prefix
 *                        from the entity name.
 * @param  jpaEnabled     resolved {@code jpa} tier toggle.
 *                        {@code true} = emit the JPA L2 cache
 *                        annotations; {@code false} = suppress.
 * @param  serviceEnabled resolved {@code service} tier toggle.
 *                        {@code true} = emit Spring L3 cache
 *                        annotations on the generated service;
 *                        {@code false} = suppress.
 * @param  operations     resolved per-operation Spring L3 cache
 *                        toggles. Only consulted when
 *                        {@link #serviceEnabled()} is {@code true}.
 * @param  behaviour      resolved scalar behaviour bundle
 *                        ({@code stampedeProtection},
 *                        {@code cacheNulls}). Sub-record introduced
 *                        to keep the parent at seven components.
 * @author                Malcolm Rozé
 * @see                   CachedConfigResolver
 * @see                   CacheOperationsConfig
 * @see                   CachedBehaviour
 * @see                   dev.daymor.ultimanexus.jvm.annotation.Cached
 * @since                 0.9.0
 */
public record CachedConfig(
    boolean enabled, String ttl, String regionPrefix, boolean jpaEnabled, boolean serviceEnabled,
    CacheOperationsConfig operations, CachedBehaviour behaviour) {

    /** Shared disabled instance — no {@code @Cached} present. */
    private static final CachedConfig DISABLED
        = new CachedConfig(false, "", "", false, false, CacheOperationsConfig.none(), CachedBehaviour.disabled());

    /**
     * Returns the shared disabled configuration used when the source
     * entity carries no {@code @Cached} annotation.
     *
     * @return the disabled configuration.
     */
    public static CachedConfig disabled() {

        return DISABLED;
    }

    /**
     * Convenience accessor: the resolved cache-stampede-protection
     * flag.
     *
     * @return whether to emit {@code @Cacheable(sync = true)} on the
     *         by-id annotation.
     */
    public boolean stampedeProtection() {

        return behaviour.stampedeProtection();
    }

    /**
     * Convenience accessor: the resolved cache-nulls flag.
     *
     * @return whether to cache {@code null} results.
     */
    public boolean cacheNulls() {

        return behaviour.cacheNulls();
    }

    /**
     * Convenience accessor: the resolved HTTP cache policy.
     *
     * @return the HTTP {@code Cache-Control} policy.
     */
    public HttpCachePolicy httpCachePolicy() {

        return behaviour.httpCachePolicy();
    }

    /**
     * Returns whether any cache annotation should be emitted on the
     * generated entity. {@code true} when the annotation is present
     * and the JPA tier toggle is {@link CacheTier#ON}.
     *
     * @return whether the entity generator should emit
     *         {@code @org.hibernate.annotations.Cache}.
     */
    public boolean emitsJpaAnnotations() {

        return enabled && jpaEnabled;
    }

    /**
     * Returns whether any cache annotation should be emitted on the
     * generated service. {@code true} when the annotation is present,
     * the service tier toggle is {@link CacheTier#ON}, and at least
     * one operation is selected via {@link #operations()}.
     *
     * @return whether the service generator should emit any of
     *         {@code @Cacheable} / {@code @CacheEvict} /
     *         {@code @CachePut}.
     */
    public boolean emitsServiceAnnotations() {

        return enabled && serviceEnabled && operations.any();
    }
}

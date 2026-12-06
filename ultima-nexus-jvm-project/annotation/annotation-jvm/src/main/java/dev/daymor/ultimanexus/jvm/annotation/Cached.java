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
 * Opt-in caching for a generated CRUD entity across both the JPA
 * second-level cache (L2) and Spring's application cache (L3).
 *
 * <p>
 * Presence of {@code @Cached} on the spec record (or class) wires
 * the generated entity through Hibernate's
 * {@code @org.hibernate.annotations.Cache} and the generated
 * service methods through Spring's
 * {@code @org.springframework.cache.annotation.Cacheable} /
 * {@code @CacheEvict} / {@code @CachePut}. The bare annotation
 * ({@code @Cached} with no attributes) enables both tiers with
 * framework defaults: a {@code 10m} TTL, region name derived from
 * the entity (lower-snake-cased), cache-stampede protection
 * ({@code sync = true}) on by-id reads, every CRUD operation
 * cached, and {@code null} results cached.
 * </p>
 *
 * <p>
 * The runtime backend is chosen by the deployment, not by the
 * annotation: drop the {@code starter-spring-cache-caffeine},
 * {@code -cache-redis}, or {@code -cache-hybrid} starter onto the
 * classpath and Spring Boot's auto-detection cascade picks it up. The same
 * entity is therefore reusable across a Caffeine-backed dev
 * deployment and a Redis-backed prod deployment without rebuild.
 * </p>
 *
 * <p>
 * <b>Auto-pairing with other annotations</b>:
 * </p>
 * <ul>
 * <li>{@code @Cached} + {@code @Persistence(immutable = true)} →
 * the JPA L2 concurrency strategy is lifted to {@code READ_ONLY}
 * and no {@code @CacheEvict} is emitted on the service tier
 * (immutable entities cannot change). Best-ROI pairing in the
 * framework; aligns with the {@code @ReadOnlyApi} profile.</li>
 * <li>{@code @Cached} + {@code @Secured} (HTTP-layer auth via
 * {@code readRoles} / {@code writeRoles}) is safe — the cache is
 * role-agnostic, the URL-layer authorisation filter runs before
 * the cached service method is invoked.</li>
 * <li>{@code @Cached} + {@code @Secured} with per-principal
 * {@code @PreAuth} SpEL referencing the current authentication
 * is a compile-time error — the cache would leak across
 * principals.</li>
 * <li>{@code @Cached} + {@code @OwnedBy} or {@code @TenantScoped}: the rows
 * are narrowed to the caller or confined to the tenant below the service,
 * so the service never lets the cache decide who may read a row. Its
 * by-id read asks the persistence layer, on every call, whether the
 * caller may read the row (the owner scope and the tenant confinement
 * apply, and the cache is not read) and only then serves the row's payload
 * from the cache. The list, the count and the existence check are not
 * cached by the service. The replies carry a {@code private}
 * {@code Cache-Control} header (varying on the tenant header for a tenant),
 * and {@code httpCacheControl = PUBLIC} is a compile-time error: a shared
 * cache keys a reply by its URL alone.</li>
 * <li>{@code @Cached} + {@code @BusinessKey(cached = true)}
 * additionally emits {@code @NaturalIdCache} on the entity.</li>
 * <li>{@code @Cached} + {@code @Observed} surfaces Micrometer
 * cache observations without further wiring.</li>
 * </ul>
 *
 * <p>
 * <b>What {@code @Cached} deliberately does NOT control</b>:
 * the cache key shape (derived from the strongly-typed ID by a
 * single framework key generator), the per-write eviction list
 * (derived from the CRUD operation set), or the cache backend
 * (a deployment-time concern selected by the starter on the
 * classpath). Customising the
 * key per-entity would break the framework's bulk-eviction and
 * natural-id-cache pairing.
 * </p>
 *
 * {@snippet :
 * // Bare: both tiers on, 10m TTL, every operation cached.
 * @GenerateStack
 * @Cached
 * public record Company(@Nullable UUID id, String name) {}
 *
 * // Tuned TTL and custom region prefix.
 * @GenerateStack
 * @Cached(ttl = "30m", regionPrefix = "tenant-companies")
 * public record Company(@Nullable UUID id, String name) {}
 *
 * // Cache findById but bypass findAll (hot reads + frequent writes).
 * @GenerateStack
 * @Cached(operations = @CacheOperations(findAll = CacheTier.OFF))
 * public record HotEntity(@Nullable UUID id, String body) {}
 *
 * // JPA L2 only (no Spring service-tier wrapping).
 * @GenerateStack
 * @Cached(service = CacheTier.OFF)
 * public record LookupRow(@Nullable UUID id, String code) {}
 *
 * // Immutable reference data — auto-pairs to READ_ONLY + no evictions.
 * @GenerateStack
 * @Persistence(immutable = true)
 * @Cached
 * public record Country(@Nullable UUID id, String iso2, String name) {}
 * }
 *
 * <p>
 * This annotation may also be written on another annotation, so that a bundle
 * such as {@link CrudApi} carries it. That is why it is retained in the class
 * file and targets annotation types: a source-retained annotation is dropped
 * when the annotation carrying it is compiled, leaving a bundle shipped in a jar
 * with none of the configuration it declares.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    CacheTier
 * @see    CacheOperations
 * @see    Persistence
 * @since  0.9.0
 */
@Target({
    ElementType.TYPE, ElementType.ANNOTATION_TYPE
})
@Retention(RetentionPolicy.CLASS)
public @interface Cached {

    /**
     * Time-to-live for cached entries, expressed as a Spring
     * duration string ({@code "10m"}, {@code "1h"},
     * {@code "30s"}, {@code "PT2H30M"}).
     *
     * <p>
     * Empty inherits the application-wide default from
     * {@code ultima-nexus.cache.default-ttl} (framework default
     * {@code 10m}). The TTL applies uniformly to every cache
     * region the annotation generates; per-region overrides live
     * on the {@code ultima-nexus.cache.regions.<region>.ttl}
     * runtime property.
     * </p>
     *
     * @return the TTL expression, or empty for the framework
     *         default
     */
    String ttl() default "";

    /**
     * Override the auto-derived cache region prefix.
     *
     * <p>
     * The framework derives region names from the entity's simple
     * name in lower-snake form (e.g. {@code Company} →
     * {@code company}, with the bounded-list region named
     * {@code company-all}, the count region named
     * {@code company-count}, and the natural-id region named
     * {@code company##NaturalId}). Set this attribute to override
     * the prefix uniformly across every region the annotation
     * generates — typically to share a region across multiple
     * entities. The prefix is fixed at build time, so it never
     * separates tenants.
     * </p>
     *
     * @return the region prefix, or empty for the auto-derived
     *         name
     */
    String regionPrefix() default "";

    /**
     * Whether the generated entity carries the JPA L2 cache
     * annotation ({@code @org.hibernate.annotations.Cache} plus,
     * where applicable, {@code @NaturalIdCache} and collection
     * cache annotations).
     *
     * <p>
     * Set to {@link CacheTier#OFF} to suppress the L2 emission
     * while keeping the Spring L3 service-tier caching active.
     * Useful when the entity is small and reads are dominated by
     * the application cache (L3 hit ratio approaches 100%, L2
     * would only add JVM heap pressure for no benefit).
     * </p>
     *
     * @return the JPA L2 tier toggle, defaulting to
     *         {@link CacheTier#ON}
     */
    CacheTier jpa() default CacheTier.ON;

    /**
     * Whether the generated service carries Spring L3 cache
     * annotations ({@code @Cacheable}, {@code @CacheEvict},
     * {@code @CachePut}, {@code @Caching}) on its CRUD methods.
     *
     * <p>
     * Set to {@link CacheTier#OFF} to suppress the L3 emission
     * while keeping the JPA L2 tier active. Useful when the JPA
     * L2 hit ratio is already 100% (typical for immutable
     * reference data pinned in memory) and the L3 interceptor
     * would only add overhead.
     * </p>
     *
     * <p>
     * On an {@code @OwnedBy} or a {@code @TenantScoped} entity the tier
     * caches only the payload of the by-id read, after the persistence
     * layer has decided, live, that the caller may read the row.
     * </p>
     *
     * @return the Spring L3 tier toggle, defaulting to
     *         {@link CacheTier#ON}
     */
    CacheTier service() default CacheTier.ON;

    /**
     * Per-operation Spring L3 cache toggles.
     *
     * <p>
     * Defaults cache every read operation the generated service
     * exposes ({@code findById}, {@code findAll},
     * {@code existsById}, aggregate, {@code count}). Set any
     * individual operation to {@link CacheTier#OFF} to suppress
     * its {@code @Cacheable} emission without affecting the
     * other operations or the JPA L2 tier. The toggles only
     * affect operations the entity actually exposes — opting out
     * of an operation the generated service does not declare is
     * a no-op.
     * </p>
     *
     * @return the per-operation toggle bundle
     */
    CacheOperations operations() default @CacheOperations;

    /**
     * Whether cache-stampede protection is enabled on
     * {@code findById} (Spring's
     * {@code @Cacheable(sync = true)} flag — at most one
     * concurrent loader per missing key).
     *
     * <p>
     * The default ({@code true}) is correct for nearly every
     * workload. Set to {@code false} only when the cache miss
     * cost is so low that the synchronisation overhead outweighs
     * the benefit — almost always a measurement-driven decision,
     * not a default.
     * </p>
     *
     * @return {@code true} to emit {@code sync = true} on the
     *         by-id {@code @Cacheable}
     */
    boolean stampedeProtection() default true;

    /**
     * Controls the {@code Cache-Control} header emitted by the
     * generated read endpoints (the by-id {@code findById}, the
     * bounded {@code findAll()}, and the no-arg {@code count()}).
     *
     * <p>
     * The {@code max-age} directive carries the resolved
     * {@link #ttl()} in seconds (or the
     * {@code ultima-nexus.cache.default-ttl} runtime fallback when
     * {@link #ttl()} is empty). The scope directive is selected by
     * the {@link HttpCachePolicy} value: {@link HttpCachePolicy#AUTO}
     * (default) picks {@code private} when the entity also carries
     * {@code @Secured}, {@code @OwnedBy} or {@code @TenantScoped} (the
     * response varies by principal or by tenant) and {@code public}
     * otherwise. {@link HttpCachePolicy#PUBLIC} is a compile-time error
     * on an {@code @OwnedBy} or a {@code @TenantScoped} entity, whose
     * replies a shared cache would hand from one caller or tenant to
     * the next.
     * </p>
     *
     * <p>
     * Write endpoints continue to emit
     * {@code Cache-Control: no-store} unconditionally — RFC 9111
     * §5.2 forbids caching state-mutating responses.
     * </p>
     *
     * @return the HTTP cache policy, defaulting to
     *         {@link HttpCachePolicy#AUTO}
     */
    HttpCachePolicy httpCacheControl() default HttpCachePolicy.AUTO;

    /**
     * Whether {@code null} method results are cached.
     *
     * <p>
     * Inert in the current framework shape because the generated
     * {@code findById} signature returns the entity directly and
     * throws on absence (the resolver wraps the underlying
     * {@code Optional<M>} via {@code orElseThrow}). The attribute
     * is kept on the surface for forward compatibility with a
     * future read shape that returns {@code Optional<M>} directly
     * — at which point this flag will gate emission of an
     * {@code unless = "#result == null"} clause to suppress caching
     * of known-absent keys.
     * </p>
     *
     * @return {@code true} to cache {@code null} results when the
     *         framework's read shape allows nulls (currently a
     *         no-op)
     */
    boolean cacheNulls() default true;
}

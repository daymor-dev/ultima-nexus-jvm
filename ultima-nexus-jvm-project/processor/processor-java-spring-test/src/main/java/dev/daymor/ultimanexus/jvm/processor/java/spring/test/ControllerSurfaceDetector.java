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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves {@link ControllerSurfaceFlags} from the entity's
 * resolved configuration.
 *
 * <p>
 * Detection is strictly <em>structural</em>: a flag is on when the
 * generated controller actually exposes the corresponding method,
 * not when a particular annotation happens to be present. This way
 * meta-annotation profiles (for example {@code @CrudApi} that
 * silently bundles {@code @Patch}) still drive correct test
 * generation.
 * </p>
 *
 * <p>
 * Classpath probes test for the presence of the OpenAPI / HATEOAS
 * test-base interfaces via the source environment.
 * When a test-base interface is missing the corresponding flag is
 * cleared and the emitter quietly skips the FT interface — generated
 * suites never reference modules the user does not depend on.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ControllerSurfaceDetector {

    /** Synthetic queryable-property path the resolver emits when full-text search is enabled. */
    private static final String SEARCH_VECTOR_PATH = "searchVector";

    /** FQN of the readable {@code @Secured} annotation. */
    private static final String SECURED_ANNOTATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.Secured";

    /** FQN of the {@code @Cached} annotation. */
    private static final String CACHED_ANNOTATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.Cached";

    /** FQN of the {@code @Observed} annotation. */
    private static final String OBSERVED_ANNOTATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.Observed";

    /** FQN of the OpenAPI FT spec interface — classpath probe. */
    private static final String OPENAPI_SPEC_FT_FQN = SpringTestClassNames.FT_OPENAPI_SPEC_TEST.canonicalName();

    /**
     * FQN of springdoc's root auto-configuration — classpath probe.
     *
     * <p>
     * The OpenAPI FT interfaces ship with the test-base bundle, so their presence alone says nothing
     * about whether the application actually serves a spec. Only springdoc does that, and it is an
     * opt-in dependency. Probing for it keeps the generated suite from asserting an OpenAPI document
     * on an application that never exposes one.
     * </p>
     */
    private static final String SPRINGDOC_CONFIGURATION_FQN = "org.springdoc.core.configuration.SpringDocConfiguration";

    /** FQN of the HATEOAS FT links interface — classpath probe. */
    private static final String HATEOAS_LINKS_FT_FQN = SpringTestClassNames.FT_HATEOAS_LINKS_TEST.canonicalName();

    /**
     * FQN of the Vaadin Spring servlet — classpath probe.
     *
     * <p>
     * Vaadin initialises for the whole application context, so a functional test starting the
     * application on a random port reaches it whether or not the entity under test declares a view.
     * Outside production mode Vaadin expects a development server that no test run provides, and the
     * context fails to start. The probe is therefore application-scoped rather than per-entity.
     * </p>
     */
    private static final String VAADIN_SPRING_SERVLET_FQN = "com.vaadin.flow.spring.SpringServlet";

    /** Cache backend probes in precedence order: hybrid (a superset) wins over its single-tier members. */
    private static final List<CacheBackendProbe> CACHE_BACKEND_PROBES = List.of(
        new CacheBackendProbe("hybrid",
            "dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.HybridCacheStatisticsProvider"),
        new CacheBackendProbe("caffeine",
            "dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.caffeine.CaffeineCacheStatisticsProvider"),
        new CacheBackendProbe("redis",
            "dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.redis.RedisCacheStatisticsProvider"));

    private ControllerSurfaceDetector() {

        // Not instantiable
    }

    /**
     * Detects which structural surfaces the entity exposes.
     *
     * @param  metadata           the resolved entity metadata
     * @param  queryConfig        the resolved {@code @Queryable}
     *                            block
     * @param  bulkConfig         the resolved {@code @Bulk} block
     * @param  hints              the resolved entity-level annotation
     *                            hints ({@code @Secured} /
     *                            {@code @Cached} presence)
     * @param  versioningStrategy the application-wide versioning
     *                            strategy name resolved from
     *                            {@code @ApiInfo(versioning = ...)}
     * @param  environment        the source environment — used to probe
     *                            for optional test-base interfaces on
     *                            the processing classpath
     * @return                    the resolved flag bundle
     */
    public static ControllerSurfaceFlags detect(
        final EntityMetadata metadata, final QueryConfig queryConfig, final BulkConfig bulkConfig,
        final EntityHints hints, final String versioningStrategy, final SourceEnvironment environment) {

        Objects.requireNonNull(metadata, "metadata");
        Objects.requireNonNull(queryConfig, "queryConfig");
        Objects.requireNonNull(bulkConfig, "bulkConfig");
        Objects.requireNonNull(hints, "hints");
        Objects.requireNonNull(versioningStrategy, "versioningStrategy");
        Objects.requireNonNull(environment, "environment");

        final CrudOperationSet ops = metadata.operations();
        final ApiMetaConfig apiMeta = metadata.apiMeta();
        final boolean openapi = environment.findType(OPENAPI_SPEC_FT_FQN).isPresent()
            && environment.findType(SPRINGDOC_CONFIGURATION_FQN).isPresent();
        final boolean hateoas = environment.findType(HATEOAS_LINKS_FT_FQN).isPresent();
        final boolean vaadin = environment.findType(VAADIN_SPRING_SERVLET_FQN).isPresent();
        final boolean mediaTypeVersioned = apiMeta.versioning().isVersioned()
            && ApiInfoConfig.Metadata.STRATEGY_MEDIA_TYPE.equals(versioningStrategy);
        final String cacheBackendName = resolveCacheBackendName(environment);

        return new ControllerSurfaceFlags(
            new ControllerSurfaceFlags.Reads(ops.hasFindById(), ops.hasExistsById(), ops.hasFindAll(), false),
            new ControllerSurfaceFlags.Queries(queryConfig.filterEnabled(), queryConfig.countEnabled(),
                queryConfig.aggregateEnabled(), hasFullTextSearch(queryConfig), queryConfig.enabled()),
            new ControllerSurfaceFlags.Writes(ops.exposesSave(), ops.hasUpdateById(), ops.hasPatchById(),
                ops.hasDeleteById(), !metadata.actions().isEmpty()),
            bulk(bulkConfig.operations()),
            new ControllerSurfaceFlags.Contract(hints.secured(), metadata.versioned(), metadata.auditable(),
                apiMeta.deprecation().deprecated(), mediaTypeVersioned),
            new ControllerSurfaceFlags.Behaviour(hints.cached(), apiMeta.idempotent(),
                queryConfig.hateoasEnabled() && hateoas, hints.observed(), metadata.rateLimit().enabled()),
            new ControllerSurfaceFlags.Classpath(openapi, hateoas, vaadin, cacheBackendName));
    }

    private static ControllerSurfaceFlags.Bulk bulk(final Set<BulkOperation> operations) {

        return new ControllerSurfaceFlags.Bulk(operations.contains(BulkOperation.SAVE_ALL),
            operations.contains(BulkOperation.UPDATE_ALL), operations.contains(BulkOperation.PATCH_ALL),
            operations.contains(BulkOperation.DELETE_ALL_BY_ID), operations.contains(BulkOperation.UPDATE_FILTERED),
            operations.contains(BulkOperation.PATCH_FILTERED), operations.contains(BulkOperation.DELETE_FILTERED));
    }

    private static boolean hasFullTextSearch(final QueryConfig queryConfig) {

        for (final QueryableProperty property: queryConfig.properties()) {

            if (SEARCH_VECTOR_PATH.equals(property.dottedPath())) {

                return true;
            }
        }
        return false;
    }

    private static @Nullable String resolveCacheBackendName(final SourceEnvironment environment) {

        for (final CacheBackendProbe probe: CACHE_BACKEND_PROBES) {

            if (environment.findType(probe.providerFqn()).isPresent()) {

                return probe.backendName();
            }
        }
        return null;
    }

    /**
     * Resolves the {@code @Secured} flag by name-matching the
     * source-level annotation mirrors. Kept here so the caller can
     * resolve it once and re-use it for both detection and
     * downstream emitters.
     *
     * @param  type the entity declaration
     * @return      {@code true} when the entity is annotated with
     *              {@code @Secured}
     */
    public static boolean hasSecuredAnnotation(final SourceType type) {

        return type.hasAnnotation(SECURED_ANNOTATION_FQN);
    }

    /**
     * Resolves the {@code @Cached} flag.
     *
     * @param  type the entity declaration
     * @return      {@code true} when the entity is annotated with
     *              {@code @Cached}
     */
    public static boolean hasCachedAnnotation(final SourceType type) {

        return type.hasAnnotation(CACHED_ANNOTATION_FQN);
    }

    /**
     * Resolves the {@code @Observed} flag.
     *
     * @param  type the entity declaration
     * @return      {@code true} when the entity is annotated with
     *              {@code @Observed}
     */
    public static boolean hasObservedAnnotation(final SourceType type) {

        return type.hasAnnotation(OBSERVED_ANNOTATION_FQN);
    }

    /**
     * Entity-level annotation hints resolved once by the caller and
     * threaded through {@link #detect(EntityMetadata, QueryConfig,
     * BulkConfig, EntityHints, String, SourceEnvironment)}.
     *
     * @param  secured  whether the entity carries {@code @Secured}
     * @param  cached   whether the entity carries {@code @Cached}
     * @param  observed whether the entity carries {@code @Observed}
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    public record EntityHints(boolean secured, boolean cached, boolean observed) {

        /** All hints off — convenience constant. */
        public static final EntityHints NONE = new EntityHints(false, false, false);
    }

    /**
     * Pairs a cache backend identifier with the statistics-provider
     * class whose presence on the test classpath signals that backend
     * is active.
     *
     * @param backendName the backend identifier as surfaced under
     *                    {@code /actuator/cachestats}
     *                    ({@code "caffeine"} / {@code "redis"} /
     *                    {@code "hybrid"})
     * @param providerFqn the statistics-provider class FQN to probe for
     */
    private record CacheBackendProbe(String backendName, String providerFqn) {}
}

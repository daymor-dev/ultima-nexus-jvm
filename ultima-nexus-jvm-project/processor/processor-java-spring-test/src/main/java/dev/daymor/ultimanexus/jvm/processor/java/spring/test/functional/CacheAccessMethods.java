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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.Objects;
import java.util.Optional;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheControlSpec;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits the {@code FTCacheStatisticsActuatorTest} template-method
 * override on a generated {@code {Entity}FT} for a {@code @Cached}
 * entity whose active cache backend was probed off the test classpath.
 *
 * <p>
 * The only override is {@code getExpectedBackendName()}, returning the
 * backend identifier ({@code "caffeine"} / {@code "redis"} /
 * {@code "hybrid"}) the detector resolved from the
 * statistics-provider class present on the classpath. The
 * {@code /actuator/cachestats} endpoint is global, so the suite is
 * mixed in per cached entity but exercises the same shared endpoint.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class CacheAccessMethods {

    /** JavaPoet {@code return} statement format emitting a string literal. */
    private static final String RETURN_LITERAL = "return $S";

    private CacheAccessMethods() {

        // Not instantiable
    }

    /**
     * Adds the {@code getExpectedBackendName} override when the cache
     * statistics suite applies; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param flags       the resolved surface flags
     */
    static void addAll(final TypeSpec.Builder typeBuilder, final ControllerSurfaceFlags flags) {

        if (!flags.hasCacheStatistics()) {

            return;
        }
        typeBuilder.addMethod(expectedBackendNameMethod(Objects.requireNonNull(flags.classpath().cacheBackendName())));
    }

    /**
     * The suite asserting the {@code Cache-Control} header the entity's read endpoint emits, chosen from the
     * entity's resolved cache-control plan: the positive {@code max-age} header, the {@code no-store} header, or
     * the absence of a {@code max-age} for an entity that opts into no HTTP caching.
     *
     * @param  flags the resolved surface flags
     * @param  spec  the resolved cache-control emission plan
     * @return       the suite to mix in, or empty when the entity has no collection endpoint to request
     */
    static Optional<ClassName> controlSuite(final ControllerSurfaceFlags flags, final CacheControlSpec spec) {

        if (!flags.reads().hasFindAll()) {

            return Optional.empty();
        }
        return Optional.of(controlSuiteOf(flags, spec));
    }

    private static ClassName controlSuiteOf(final ControllerSurfaceFlags flags, final CacheControlSpec spec) {

        if (!flags.behaviour().isCached() || !spec.enabled()) {

            return FtFactSuiteNames.UNCACHED_RESOURCE;
        }

        if (spec.suppressCaching()) {

            return FtFactSuiteNames.CACHE_NO_STORE;
        }
        return SpringTestClassNames.FT_CACHE_CONTROL_TEST;
    }

    /**
     * Adds the {@code expectedCacheControlValue} override when the entity
     * emits a positive HTTP {@code Cache-Control} header, so the
     * {@code FTCacheControlHeaderTest} suite asserts the exact
     * {@code max-age}/scope the codegen bakes in (not merely its
     * presence). Left untouched for a {@code no-store} or uncached
     * entity, which are given their own suites.
     *
     * @param typeBuilder the FT class builder
     * @param flags       the resolved surface flags
     * @param spec        the resolved cache-control emission plan
     */
    static void addExpectedCacheControlValue(
        final TypeSpec.Builder typeBuilder, final ControllerSurfaceFlags flags, final CacheControlSpec spec) {

        if (!flags.behaviour().isCached() || !spec.enabled() || spec.suppressCaching()) {

            return;
        }
        typeBuilder.addMethod(expectedCacheControlValueMethod(spec.maxAgeSeconds() + ", " + spec.scope()));
    }

    private static MethodSpec expectedBackendNameMethod(final String backendName) {

        return MethodSpec.methodBuilder("getExpectedBackendName")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_LITERAL, backendName)
            .build();
    }

    private static MethodSpec expectedCacheControlValueMethod(final String directives) {

        return MethodSpec.methodBuilder("expectedCacheControlValue")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_LITERAL, "max-age=" + directives)
            .build();
    }
}

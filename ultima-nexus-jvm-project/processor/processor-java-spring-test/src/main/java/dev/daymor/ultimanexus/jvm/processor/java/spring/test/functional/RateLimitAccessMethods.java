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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Chooses the rate-limit suite of a generated {@code {Entity}FT} for an
 * entity that carries {@code @RateLimit}, and emits its template-method
 * override.
 *
 * <p>
 * The generated {@code getRateLimitedEndpointPath()} returns the
 * entity's REST path. Under a rejecting policy {@code FTRateLimitTest}
 * drives repeated GETs against it to exhaust the bucket and assert the
 * {@code 429} rejection plus the {@code RateLimit-*} observability
 * headers; under a throttling one {@code FTRateLimitThrottleTest} drives
 * past the bucket and asserts every request is held and served instead.
 * The two are exclusive: a throttled endpoint never answers the
 * {@code 429} the first suite waits for.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RateLimitAccessMethods {

    /** The {@code onExceed} value that holds an exhausted caller instead of refusing it. */
    private static final String THROTTLE = "THROTTLE";

    private RateLimitAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the rejecting rate-limit suite should be mixed in:
     * the entity carries a rejecting {@code @RateLimit} and exposes a
     * find-all GET surface to probe.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the suite applies
     */
    static boolean rejects(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return probed(flags) && !isThrottled(metadata);
    }

    /**
     * Returns whether the throttling rate-limit suite should be mixed in:
     * the entity carries a throttling {@code @RateLimit} and exposes a
     * find-all GET surface to probe.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the suite applies
     */
    static boolean throttles(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return probed(flags) && isThrottled(metadata);
    }

    /**
     * Returns the rate-limit suite the generated FT implements: the rejecting one, the throttling one, or none.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          the suite's interface, or an empty list when neither applies
     */
    static List<ClassName> interfaces(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (rejects(metadata, flags)) {

            return List.of(SpringTestClassNames.FT_RATE_LIMIT_TEST);
        }

        if (throttles(metadata, flags)) {

            return List.of(SpringTestClassNames.FT_RATE_THROTTLE_TEST);
        }
        return List.of();
    }

    private static boolean probed(final ControllerSurfaceFlags flags) {

        return flags.behaviour().isRateLimited() && flags.reads().hasFindAll();
    }

    private static boolean isThrottled(final EntityMetadata metadata) {

        return THROTTLE.equalsIgnoreCase(metadata.rateLimit().onExceed().strip());
    }

    /**
     * Adds the rate-limited-endpoint-path override to the builder
     * when the suite applies; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (probed(flags)) {

            typeBuilder.addMethod(rateLimitedEndpointPathMethod(EmitterSupport.apiPath(metadata.restPath())));
        }
    }

    private static MethodSpec rateLimitedEndpointPathMethod(final String path) {

        return MethodSpec.methodBuilder("getRateLimitedEndpointPath")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", path)
            .build();
    }
}

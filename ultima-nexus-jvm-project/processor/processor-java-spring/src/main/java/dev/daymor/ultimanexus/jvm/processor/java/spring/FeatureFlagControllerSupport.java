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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.featureflag.FeatureFlagConfig;

/**
 * Stamps the runtime feature-flag marker onto a generated controller.
 *
 * <p>
 * The user-facing {@code @FeatureFlag} is not retained at runtime, so its
 * resolved values are copied onto the runtime marker the interceptor
 * reads — the same arrangement the rate-limit marker uses, and the
 * reason no reflection over a vanished annotation is needed at request
 * time.
 * </p>
 *
 * <p>
 * Members that match the marker's own defaults are omitted, so a
 * generated controller carries only what actually differs and the
 * emitted source stays readable.
 * </p>
 *
 * {@snippet :
 * FeatureFlagControllerSupport.addFeatureFlagIfNeeded(builder, metadata.featureFlag());
 * }
 *
 * @author Malcolm Rozé
 * @see    FeatureFlagConfig
 * @since  0.9.0
 */
public final class FeatureFlagControllerSupport {

    /** FQN of the runtime marker in the feature-flag web module. */
    private static final ClassName FEATURE_GATED
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.featureflag", "FeatureGated");

    /** {@code @FeatureGated.value} member name. */
    private static final String VALUE = "value";

    /** {@code @FeatureGated.fallback} member name. */
    private static final String FALLBACK = "fallback";

    /** {@code @FeatureGated.tenantAware} member name. */
    private static final String TENANT_AWARE = "tenantAware";

    private FeatureFlagControllerSupport() {

        // Not instantiable
    }

    /**
     * Adds the runtime marker when the entity declares a gate.
     *
     * @param builder the generated controller being built.
     * @param config  the resolved feature-flag gate.
     */
    public static void addFeatureFlagIfNeeded(final TypeSpec.Builder builder, final FeatureFlagConfig config) {

        if (!config.gated()) {

            return;
        }
        builder.addAnnotation(build(config));
    }

    private static AnnotationSpec build(final FeatureFlagConfig config) {

        final AnnotationSpec.Builder marker
            = AnnotationSpec.builder(FEATURE_GATED).addMember(VALUE, "$S", config.flag());

        if (config.fallback()) {

            marker.addMember(FALLBACK, "$L", true);
        }

        if (!config.tenantAware()) {

            marker.addMember(TENANT_AWARE, "$L", false);
        }
        return marker.build();
    }
}

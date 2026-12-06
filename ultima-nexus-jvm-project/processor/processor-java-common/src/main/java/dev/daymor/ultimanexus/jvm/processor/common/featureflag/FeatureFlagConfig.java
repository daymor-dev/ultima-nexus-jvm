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

package dev.daymor.ultimanexus.jvm.processor.common.featureflag;

/**
 * Per-entity feature-flag metadata resolved from the
 * {@code @FeatureFlag} annotation. Components are vendor-neutral — the
 * Spring-specific emitter maps them onto the runtime marker the
 * framework's flag interceptor reads.
 *
 * <p>
 * Returned by {@link dev.daymor.ultimanexus.jvm.processor.common.featureflag.SourceFeatureFlagReader#read}; consumed by
 * the
 * controller, action, and frontend generators to gate the emitted
 * surface. {@link #ABSENT} represents the zero-annotation baseline — no
 * marker is emitted, so the capability is always available.
 * </p>
 *
 * @param  gated       {@code true} when {@code @FeatureFlag} was present
 *                     with a non-blank name on the source entity.
 * @param  flag        the flag name governing the annotated target.
 * @param  fallback    the decision applied when the flag cannot be
 *                     evaluated.
 * @param  tenantAware whether the flag is evaluated against the
 *                     caller's tenant.
 * @author             Malcolm Rozé
 * @see                dev.daymor.ultimanexus.jvm.processor.common.featureflag.SourceFeatureFlagReader
 * @see                dev.daymor.ultimanexus.jvm.annotation.FeatureFlag
 * @since              0.9.0
 */
public record FeatureFlagConfig(boolean gated, String flag, boolean fallback, boolean tenantAware) {

    /** Baseline returned when {@code @FeatureFlag} is absent or blank. */
    public static final FeatureFlagConfig ABSENT = new FeatureFlagConfig(false, "", false, true);

    /**
     * Returns the zero-annotation baseline — an ungated capability.
     *
     * @return the baseline config.
     */
    public static FeatureFlagConfig absent() {

        return ABSENT;
    }
}

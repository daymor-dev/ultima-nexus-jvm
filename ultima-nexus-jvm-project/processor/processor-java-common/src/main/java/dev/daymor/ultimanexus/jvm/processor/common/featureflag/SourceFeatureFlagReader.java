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

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;

/**
 * Reads {@code @FeatureFlag} off a language-neutral declaration.
 *
 * <p>
 * The declaration is a {@link SourceElement} rather than a type, because a flag
 * gates either a whole entity or a single business action, and the method-level
 * declaration overrides the entity-level one for that operation.
 * </p>
 *
 * {@snippet :
 *
 * FeatureFlagConfig config = SourceFeatureFlagReader.read(sourceType);
 *
 * if (config.gated()) {
 *
 *     // emit the flag guard for config.flag()
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FeatureFlagConfig
 * @since  0.9.0
 */
public final class SourceFeatureFlagReader {

    /** The annotation declaring that a surface is gated behind a feature flag. */
    public static final String FEATURE_FLAG_FQN = "dev.daymor.ultimanexus.jvm.annotation.FeatureFlag";

    /** The {@code @FeatureFlag.value} attribute name. */
    private static final String VALUE_ATTR = "value";

    /** The {@code @FeatureFlag.fallback} attribute name. */
    private static final String FALLBACK_ATTR = "fallback";

    /** The {@code @FeatureFlag.tenantAware} attribute name. */
    private static final String TENANT_AWARE_ATTR = "tenantAware";

    private SourceFeatureFlagReader() {

        // Not instantiable
    }

    /**
     * Reads the feature-flag metadata declared on the given declaration.
     *
     * @param  element the annotated declaration — an entity type or a
     *                 business-action method
     * @return         the resolved config, never {@code null}
     */
    public static FeatureFlagConfig read(final SourceElement element) {

        final Optional<SourceAnnotation> annotation = element.annotation(FEATURE_FLAG_FQN);

        if (annotation.isEmpty()) {

            return FeatureFlagConfig.absent();
        }
        final SourceAnnotation flagAnnotation = annotation.get();
        final String flag = flagAnnotation.stringValue(VALUE_ATTR).orElse("");

        if (flag.isBlank()) {

            return FeatureFlagConfig.absent();
        }
        return new FeatureFlagConfig(true, flag, flagAnnotation.booleanValue(FALLBACK_ATTR).orElse(false),
            flagAnnotation.booleanValue(TENANT_AWARE_ATTR).orElse(true));
    }
}

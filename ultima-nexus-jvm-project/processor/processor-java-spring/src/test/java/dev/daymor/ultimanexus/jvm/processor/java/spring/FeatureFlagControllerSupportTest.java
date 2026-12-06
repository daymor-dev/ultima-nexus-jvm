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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.featureflag.FeatureFlagConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FeatureFlagControllerSupport}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FeatureFlagControllerSupportTest {

    /** The flag under test. */
    private static final String FLAG = "new-checkout";

    /**
     * The emitted runtime marker.
     *
     * <p>
     * Fully qualified because a bare {@code TypeSpec} renders without an
     * enclosing {@code JavaFile} to shorten it into an import.
     * </p>
     */
    private static final String MARKER = "@dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureGated";

    @Test
    void shouldEmitNothingWhenTheEntityIsUngated() {

        assertThat(render(FeatureFlagConfig.absent())).doesNotContain(MARKER);
    }

    @Test
    void shouldEmitTheMarkerCarryingTheFlagName() {

        final String source = render(new FeatureFlagConfig(true, FLAG, false, true));

        assertThat(source).contains(MARKER).contains('"' + FLAG + '"');
    }

    @Test
    void shouldOmitMembersThatMatchTheMarkerDefaults() {

        final String source = render(new FeatureFlagConfig(true, FLAG, false, true));

        assertThat(source).doesNotContain("fallback").doesNotContain("tenantAware");
    }

    @Test
    void shouldEmitTheFallbackWhenItOpensTheCapability() {

        assertThat(render(new FeatureFlagConfig(true, FLAG, true, true))).contains("fallback = true");
    }

    @Test
    void shouldEmitTenantAwarenessWhenItIsSwitchedOff() {

        assertThat(render(new FeatureFlagConfig(true, FLAG, false, false))).contains("tenantAware = false");
    }

    private static String render(final FeatureFlagConfig config) {

        final TypeSpec.Builder builder = TypeSpec.classBuilder("OrderController").addModifiers(Modifier.PUBLIC);
        FeatureFlagControllerSupport.addFeatureFlagIfNeeded(builder, config);
        return builder.build().toString();
    }
}

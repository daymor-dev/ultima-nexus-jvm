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

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the neutral {@code @FeatureFlag} reader.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceFeatureFlagReaderTest {

    /** The qualified name of the type used by the probes. */
    private static final String VOUCHER_FQN = "com.example.Voucher";

    /** The flag name used by the probes. */
    private static final String FLAG = "vouchers.enabled";

    /** The attribute naming the flag. */
    private static final String VALUE_ATTR = "value";

    private static FakeSourceType voucher() {

        return FakeSourceType.of(VOUCHER_FQN, SourceShape.RECORD, List.of("id"), List.of());
    }

    @Test
    @DisplayName("Should report absent when the annotation is not present")
    void shouldReportAbsentWhenAnnotationMissing() {

        // Arrange
        final FakeSourceType type = voucher();

        // Act
        final FeatureFlagConfig result = SourceFeatureFlagReader.read(type);

        // Assert
        assertThat(result.gated()).isFalse();
    }

    @Test
    @DisplayName("Should report absent when the flag name is blank")
    void shouldReportAbsentWhenFlagNameBlank() {

        // Arrange
        final FakeSourceType type = voucher()
            .withAnnotation(FakeSourceAnnotation.of(SourceFeatureFlagReader.FEATURE_FLAG_FQN).with(VALUE_ATTR, "   "));

        // Act
        final FeatureFlagConfig result = SourceFeatureFlagReader.read(type);

        // Assert
        assertThat(result.gated()).isFalse();
    }

    @Test
    @DisplayName("Should default fallback off and tenant-awareness on")
    void shouldDefaultFallbackOffAndTenantAwarenessOn() {

        // Arrange
        final FakeSourceType type = voucher()
            .withAnnotation(FakeSourceAnnotation.of(SourceFeatureFlagReader.FEATURE_FLAG_FQN).with(VALUE_ATTR, FLAG));

        // Act
        final FeatureFlagConfig result = SourceFeatureFlagReader.read(type);

        // Assert
        assertThat(result.gated()).isTrue();
        assertThat(result.flag()).isEqualTo(FLAG);
        assertThat(result.fallback()).isFalse();
        assertThat(result.tenantAware()).isTrue();
    }

    @Test
    @DisplayName("Should read the written fallback and tenant-awareness")
    void shouldReadWrittenFallbackAndTenantAwareness() {

        // Arrange
        final FakeSourceType type
            = voucher().withAnnotation(FakeSourceAnnotation.of(SourceFeatureFlagReader.FEATURE_FLAG_FQN)
                .with(VALUE_ATTR, FLAG)
                .with("fallback", true)
                .with("tenantAware", false));

        // Act
        final FeatureFlagConfig result = SourceFeatureFlagReader.read(type);

        // Assert
        assertThat(result.fallback()).isTrue();
        assertThat(result.tenantAware()).isFalse();
    }

    @Test
    @DisplayName("Should report absent when only unrelated annotations are present")
    void shouldReportAbsentWhenOnlyUnrelatedAnnotationsPresent() {

        // Arrange
        final FakeSourceType type
            = voucher().withAnnotation(FakeSourceAnnotation.of("dev.daymor.ultimanexus.jvm.annotation.Queryable"));

        // Act
        final FeatureFlagConfig result = SourceFeatureFlagReader.read(type);

        // Assert
        assertThat(result.gated()).isFalse();
    }
}

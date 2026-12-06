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

package dev.daymor.ultimanexus.jvm.processor.common.openapi;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the neutral {@code @ApiMeta} reader.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceApiMetaReaderTest {

    /** The qualified name of the type used by the probes. */
    private static final String VOUCHER_FQN = "com.example.Voucher";

    /** The first tag the ordering probe writes. */
    private static final String FIRST_TAG = "zeta";

    /** The second tag the ordering probe writes. */
    private static final String SECOND_TAG = "alpha";

    /** The date the deprecation probe writes as the since-date. */
    private static final String SINCE_DATE = "2026-01-01";

    /** The date the deprecation probe writes as the sunset-date. */
    private static final String SUNSET_DATE = "2026-12-31";

    /** The replacement path the deprecation probe writes. */
    private static final String REPLACEMENT_PATH = "/api/v2/vouchers";

    /** The JSON media type used by the content-type probe. */
    private static final String JSON_TYPE = "application/json";

    /** The XML media type used by the content-type probe. */
    private static final String XML_TYPE = "application/xml";

    private static FakeSourceType voucher() {

        return FakeSourceType.of(VOUCHER_FQN, SourceShape.RECORD, List.of("id"), List.of());
    }

    private static FakeSourceAnnotation apiMeta() {

        return FakeSourceAnnotation.of(ApiMetaResolver.API_META_FQN);
    }

    @Test
    @DisplayName("Should report disabled when the annotation is absent")
    void shouldReportDisabledWhenAnnotationAbsent() {

        // Arrange
        final FakeSourceType type = voucher();

        // Act
        final ApiMetaConfig result = SourceApiMetaReader.read(type);

        // Assert
        assertThat(result.enabled()).isFalse();
    }

    @Test
    @DisplayName("Should default the version to one when it is not written")
    void shouldDefaultVersionToOneWhenNotWritten() {

        // Arrange
        final FakeSourceType type = voucher().withAnnotation(apiMeta());

        // Act
        final ApiMetaConfig result = SourceApiMetaReader.read(type);

        // Assert
        assertThat(result.enabled()).isTrue();
        assertThat(result.versioning().version()).isEqualTo(1);
        assertThat(result.versioning().idempotent()).isFalse();
    }

    @Test
    @DisplayName("Should keep the order tags were written in")
    void shouldKeepWrittenTagOrder() {

        // Arrange
        final FakeSourceType type
            = voucher().withAnnotation(apiMeta().with("tags", List.of(FIRST_TAG, SECOND_TAG, "mid")));

        // Act
        final ApiMetaConfig result = SourceApiMetaReader.read(type);

        // Assert
        assertThat(result.tags()).containsExactly(FIRST_TAG, SECOND_TAG, "mid");
    }

    @Test
    @DisplayName("Should read the deprecation attributes")
    void shouldReadDeprecationAttributes() {

        // Arrange
        final FakeSourceType type = voucher().withAnnotation(apiMeta().with("deprecated", true)
            .with("deprecatedSince", SINCE_DATE)
            .with("sunsetAt", SUNSET_DATE)
            .with("replacedBy", REPLACEMENT_PATH));

        // Act
        final ApiMetaConfig result = SourceApiMetaReader.read(type);

        // Assert
        assertThat(result.deprecation().deprecated()).isTrue();
        assertThat(result.deprecation().deprecatedSince()).isEqualTo(SINCE_DATE);
        assertThat(result.deprecation().sunsetAt()).isEqualTo(SUNSET_DATE);
        assertThat(result.deprecation().replacedBy()).isEqualTo(REPLACEMENT_PATH);
    }

    @Test
    @DisplayName("Should read the produces and consumes content types")
    void shouldReadContentTypes() {

        // Arrange
        final FakeSourceType type = voucher().withAnnotation(
            apiMeta().with("produces", List.of(JSON_TYPE)).with("consumes", List.of(JSON_TYPE, XML_TYPE)));

        // Act
        final ApiMetaConfig result = SourceApiMetaReader.read(type);

        // Assert
        assertThat(result.contentTypes().produces()).containsExactly(JSON_TYPE);
        assertThat(result.contentTypes().consumes()).containsExactly(JSON_TYPE, XML_TYPE);
    }
}

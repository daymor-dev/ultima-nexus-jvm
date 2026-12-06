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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ApiInfoConfig} and its nested sub-records.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApiInfoConfigTest {

    /** Prod server URL shared across multiple assertions. */
    private static final String PROD_SERVER = "https://prod.example.com";

    /** Staging server URL shared across multiple assertions. */
    private static final String STAGING_SERVER = "https://staging.example.com";

    /** Custom vendor token shared across multiple assertions. */
    private static final String CUSTOM_VENDOR = "acme";

    @Test
    void shouldReturnInertDefaultWhenAnnotationAbsent() {

        final ApiInfoConfig disabled = ApiInfoConfig.disabled();

        assertThat(disabled.enabled()).isFalse();
        assertThat(disabled.title()).isEmpty();
        assertThat(disabled.contact().isEmpty()).isTrue();
        assertThat(disabled.license().isEmpty()).isTrue();
        assertThat(disabled.metadata().servers()).isEmpty();
    }

    @Test
    void shouldDefensivelyCopyServerListAndPreserveOrder() {

        final List<String> source = new ArrayList<>(List.of(PROD_SERVER, STAGING_SERVER));
        final ApiInfoConfig.Metadata metadata = new ApiInfoConfig.Metadata(source, "https://example.com/tos",
            CUSTOM_VENDOR, ApiInfoConfig.Metadata.STRATEGY_URL);

        source.add("https://dev.example.com");

        assertThat(metadata.servers()).containsExactly(PROD_SERVER, STAGING_SERVER);
        assertThat(metadata.mediaTypeVendor()).isEqualTo(CUSTOM_VENDOR);
        assertThatThrownBy(() -> metadata.servers().add("https://qa.example.com"))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldNormaliseEmptyVendorToDefault() {

        final ApiInfoConfig.Metadata metadata
            = new ApiInfoConfig.Metadata(List.of(), "", "", ApiInfoConfig.Metadata.STRATEGY_URL);

        assertThat(metadata.mediaTypeVendor()).isEqualTo(ApiInfoConfig.Metadata.DEFAULT_MEDIA_TYPE_VENDOR);
    }

    @Test
    void shouldNormaliseEmptyStrategyToUrl() {

        final ApiInfoConfig.Metadata metadata = new ApiInfoConfig.Metadata(List.of(), "", CUSTOM_VENDOR, "");

        assertThat(metadata.versioningStrategy()).isEqualTo(ApiInfoConfig.Metadata.STRATEGY_URL);
    }

    @Test
    void shouldRenderVendorMediaTypeForCustomVendor() {

        final ApiInfoConfig.Metadata metadata
            = new ApiInfoConfig.Metadata(List.of(), "", CUSTOM_VENDOR, ApiInfoConfig.Metadata.STRATEGY_URL);

        assertThat(metadata.vendorMediaType()).isEqualTo("application/vnd." + CUSTOM_VENDOR + "+json");
    }

    @Test
    void shouldRejectNullVendor() {

        assertThatThrownBy(() -> new ApiInfoConfig.Metadata(List.of(), "", null, ApiInfoConfig.Metadata.STRATEGY_URL))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("mediaTypeVendor");
    }

    @Test
    void shouldRejectNullStrategy() {

        assertThatThrownBy(() -> new ApiInfoConfig.Metadata(List.of(), "", CUSTOM_VENDOR, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("versioningStrategy");
    }

    @Test
    void shouldReportContactEmptyWhenAllFieldsBlank() {

        assertThat(ApiInfoConfig.Contact.EMPTY.isEmpty()).isTrue();
        assertThat(new ApiInfoConfig.Contact("name", "", "").isEmpty()).isFalse();
        assertThat(new ApiInfoConfig.Contact("", "email", "").isEmpty()).isFalse();
    }

    @Test
    void shouldReportLicenseEmptyWhenAllFieldsBlank() {

        assertThat(ApiInfoConfig.License.EMPTY.isEmpty()).isTrue();
        assertThat(new ApiInfoConfig.License("Apache-2.0", "").isEmpty()).isFalse();
    }

    @Test
    void shouldRejectNullComponents() {

        assertThatThrownBy(() -> new ApiInfoConfig(true, null, "", "", ApiInfoConfig.Contact.EMPTY,
            ApiInfoConfig.License.EMPTY, ApiInfoConfig.Metadata.EMPTY)).isInstanceOf(NullPointerException.class)
            .hasMessage("title");
    }
}

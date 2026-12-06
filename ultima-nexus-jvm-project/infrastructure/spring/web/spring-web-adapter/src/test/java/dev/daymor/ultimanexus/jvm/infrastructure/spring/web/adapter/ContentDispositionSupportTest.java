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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ContentDispositionSupport}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DisplayName("ContentDispositionSupport")
class ContentDispositionSupportTest {

    /** A representative stored filename. */
    private static final String FILENAME = "track.mp3";

    /** The disposition rendering content in place. */
    private static final String INLINE = "inline";

    @Test
    @DisplayName("should render media inline when the policy is automatic")
    void shouldRenderInlineWhenContentTypeIsMedia() {

        final String header = ContentDispositionSupport.header("audio/mpeg", FILENAME);

        assertThat(header).startsWith(INLINE).contains(FILENAME);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "audio/mpeg", "video/mp4", "image/png", "text/plain", "application/pdf"
    })
    @DisplayName("should render every browser-renderable type inline")
    void shouldRenderInlineWhenTypeIsBrowserRenderable(final String contentType) {

        assertThat(ContentDispositionSupport.rendersInline(contentType)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "application/zip", "application/octet-stream", "application/vnd.ms-excel"
    })
    @DisplayName("should download every type a browser cannot render")
    void shouldDownloadWhenTypeIsNotBrowserRenderable(final String contentType) {

        assertThat(ContentDispositionSupport.rendersInline(contentType)).isFalse();
    }

    @Test
    @DisplayName("should download when the stored content type is absent")
    void shouldDownloadWhenContentTypeIsNull() {

        assertThat(ContentDispositionSupport.rendersInline(null)).isFalse();
    }

    @Test
    @DisplayName("should ignore content-type parameters when deciding")
    void shouldIgnoreParametersWhenContentTypeCarriesCharset() {

        assertThat(ContentDispositionSupport.rendersInline("text/plain; charset=UTF-8")).isTrue();
    }

    @Test
    @DisplayName("should match the content type case-insensitively")
    void shouldMatchCaseInsensitivelyWhenContentTypeIsUppercase() {

        assertThat(ContentDispositionSupport.rendersInline("AUDIO/MPEG")).isTrue();
    }

    @Test
    @DisplayName("should download when the explicit policy overrides a renderable type")
    void shouldDownloadWhenExplicitPolicyOverridesMediaType() {

        assertThat(ContentDispositionSupport.attachment(FILENAME)).startsWith("attachment");
    }

    @Test
    @DisplayName("should omit the filename when none is stored")
    void shouldOmitFilenameWhenFilenameIsNull() {

        assertThat(ContentDispositionSupport.inline(null)).isEqualTo(INLINE);
    }

    @Test
    @DisplayName("should encode a filename carrying a quote rather than corrupt the header")
    void shouldEncodeFilenameWhenFilenameCarriesQuote() {

        final String header = ContentDispositionSupport.inline("a\"b.mp3");

        assertThat(header).startsWith(INLINE).doesNotContain("\"a\"b.mp3\"");
    }

    @Test
    @DisplayName("should encode a non-ASCII filename")
    void shouldEncodeFilenameWhenFilenameIsNonAscii() {

        final String header = ContentDispositionSupport.inline("曲.mp3");

        assertThat(header).contains("filename*=");
    }
}

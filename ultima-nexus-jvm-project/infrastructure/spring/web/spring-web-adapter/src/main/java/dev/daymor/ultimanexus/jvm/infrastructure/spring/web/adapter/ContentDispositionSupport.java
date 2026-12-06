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

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ContentDisposition;

/**
 * Builds the {@code Content-Disposition} header of a stored-file download.
 *
 * <p>
 * The header decides whether a browser renders the bytes or saves them, and
 * the right answer follows from what the file is: a track or a cover image
 * should play or render in place, a scanned invoice should be saved. The
 * automatic policy therefore chooses from the stored content type, and the
 * filename is encoded rather than concatenated so a name carrying a quote,
 * a newline, or non-ASCII characters cannot corrupt or inject a header.
 * </p>
 *
 * {@snippet :
 *
 * String header = ContentDispositionSupport.header("audio/mpeg", "track.mp3");
 * // inline; filename="track.mp3"
 * }
 *
 * @author Malcolm Rozé
 * @see    ContentDisposition
 * @since  0.9.0
 */
public final class ContentDispositionSupport {

    /** The content types rendered in place rather than downloaded. */
    private static final Set<String> INLINE_TYPES = Set.of("application/pdf");

    /** The content-type prefixes rendered in place rather than downloaded. */
    private static final Set<String> INLINE_PREFIXES = Set.of("audio/", "video/", "image/", "text/");

    private ContentDispositionSupport() {

        // Not instantiable
    }

    /**
     * Builds the header for the automatic policy, choosing from the stored
     * content type.
     *
     * @param  contentType the stored content type, may be {@code null}.
     * @param  filename    the stored filename, may be {@code null}.
     * @return             the header value, never {@code null}.
     */
    public static String header(final @Nullable String contentType, final @Nullable String filename) {

        if (rendersInline(contentType)) {

            return inline(filename);
        }
        return attachment(filename);
    }

    /**
     * Builds a header rendering the file in place.
     *
     * @param  filename the stored filename, may be {@code null}.
     * @return          the header value, never {@code null}.
     */
    public static String inline(final @Nullable String filename) {

        return build(ContentDisposition.inline(), filename);
    }

    /**
     * Builds a header saving the file rather than rendering it.
     *
     * @param  filename the stored filename, may be {@code null}.
     * @return          the header value, never {@code null}.
     */
    public static String attachment(final @Nullable String filename) {

        return build(ContentDisposition.attachment(), filename);
    }

    private static String build(final ContentDisposition.Builder builder, final @Nullable String filename) {

        if (filename != null) {

            // The single-argument form emits the name raw, so a non-ASCII filename would travel as
            // bytes a client must guess the encoding of. Naming the charset selects the RFC 5987
            // `filename*=UTF-8\'\'…` form, which every current client decodes, and leaves a plain
            // ASCII name in its simple quoted form.
            builder.filename(filename, StandardCharsets.UTF_8);
        }
        return builder.build().toString();
    }

    /**
     * Returns whether a browser should render the content type in place.
     *
     * @param  contentType the stored content type, may be {@code null}.
     * @return             {@code true} when the type renders in place.
     */
    public static boolean rendersInline(final @Nullable String contentType) {

        if (contentType == null) {

            return false;
        }
        final String normalized = contentType.toLowerCase(Locale.ROOT).split(";", 2)[0].trim();

        return INLINE_TYPES.contains(normalized) || INLINE_PREFIXES.stream().anyMatch(normalized::startsWith);
    }
}

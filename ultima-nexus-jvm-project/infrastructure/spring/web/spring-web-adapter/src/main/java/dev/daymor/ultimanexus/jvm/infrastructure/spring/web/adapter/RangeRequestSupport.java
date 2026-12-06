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

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpRange;

import dev.daymor.ultimanexus.jvm.application.contract.file.ByteRange;
import dev.daymor.ultimanexus.jvm.application.exception.RangeNotSatisfiableException;

/**
 * Range-request (RFC 9110 §14) helpers for generated download endpoints that
 * stream a stored object.
 *
 * <p>
 * Spring resolves {@code Range} on its own when a controller returns a
 * {@code Resource} — but explicitly not for an {@code InputStreamResource},
 * which is what a streamed download of an arbitrarily large object must be. A
 * streamed body cannot be re-read to slice it after the fact, so the range has
 * to be applied where the bytes are produced. These helpers translate the
 * inbound header into the framework's neutral {@link ByteRange} so the storage
 * backend can seek, and build the {@code Content-Range} the response owes in
 * return.
 * </p>
 *
 * <p>
 * Only the first range of a multi-range request is honoured. Answering several
 * ranges at once means composing a {@code multipart/byteranges} body, which no
 * media player asks for and which every storage backend would then have to
 * assemble; serving the first range is a response RFC 9110 permits and every
 * client understands.
 * </p>
 *
 * {@snippet :
 *
 * final ByteRange range = RangeRequestSupport.resolve(rangeHeader, size);
 *
 * if (range == null) {
 *
 *     return ResponseEntity.ok().body(new InputStreamResource(content.content()));
 * }
 *
 * return ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)
 *     .header(HttpHeaders.CONTENT_RANGE, RangeRequestSupport.contentRange(range, size))
 *     .body(new InputStreamResource(ranged.content()));
 * }
 *
 * @author Malcolm Rozé
 * @see    ByteRange
 * @since  0.9.0
 */
public final class RangeRequestSupport {

    /** The {@code Accept-Ranges} value a range-capable endpoint advertises. */
    public static final String BYTES_UNIT = "bytes";

    private RangeRequestSupport() {

        // Not instantiable
    }

    /**
     * Resolves an inbound {@code Range} header against a known object length.
     *
     * <p>
     * Answers {@code null} when the header is absent or unparseable, which
     * both mean "send the whole object": RFC 9110 §14.2 requires a malformed
     * {@code Range} to be ignored rather than rejected, so a broken client
     * still gets its bytes.
     * </p>
     *
     * @param  rangeHeader                  the raw {@code Range} header, or
     *                                      {@code null} when absent.
     * @param  totalLength                  the object's full length in bytes.
     * @return                              the resolved range, or {@code null}
     *                                      when the whole object should be
     *                                      sent.
     * @throws RangeNotSatisfiableException when the header is well formed but
     *                                      asks for bytes the object does not
     *                                      have.
     */
    public static @Nullable ByteRange resolve(@Nullable final String rangeHeader, final long totalLength) {

        final HttpRange first = firstRangeOf(rangeHeader);

        if (first == null) {

            return null;
        }
        final ByteRange requested = toByteRange(first, totalLength);
        final ByteRange resolved = resolveOrNull(requested, totalLength);

        if (resolved == null) {

            throw new RangeNotSatisfiableException("Requested range '"
                + rangeHeader
                + "' lies outside the object, which is "
                + totalLength
                + " bytes long", totalLength);
        }

        return resolved;
    }

    private static @Nullable ByteRange resolveOrNull(@Nullable final ByteRange requested, final long totalLength) {

        if (requested == null) {

            return null;
        }

        return requested.resolve(totalLength);
    }

    // RFC 9110 §14.2 requires a malformed Range to be ignored rather than rejected, so an
    // unparseable header answers null — meaning "send the whole object" — instead of failing a
    // request a broken client could not fix.
    private static @Nullable HttpRange firstRangeOf(@Nullable final String rangeHeader) {

        if (rangeHeader == null || rangeHeader.isBlank()) {

            return null;
        }
        final List<HttpRange> parsed = parseOrEmpty(rangeHeader);

        if (parsed.isEmpty()) {

            return null;
        }

        return parsed.get(0);
    }

    private static List<HttpRange> parseOrEmpty(final String rangeHeader) {

        try {

            return HttpRange.parseRanges(rangeHeader);
        } catch (final IllegalArgumentException exception) {

            return List.of();
        }
    }

    /**
     * Builds the {@code Content-Range} header a partial response owes.
     *
     * @param  range       the resolved range being sent.
     * @param  totalLength the object's full length in bytes.
     * @return             the header value, never {@code null}.
     */
    public static String contentRange(final ByteRange range, final long totalLength) {

        return BYTES_UNIT + ' ' + range.firstByte() + '-' + range.lastByte() + '/' + totalLength;
    }

    /**
     * Builds the {@code Content-Range} header a 416 response owes.
     *
     * @param  totalLength the object's full length in bytes.
     * @return             the header value, never {@code null}.
     */
    public static String unsatisfiedContentRange(final long totalLength) {

        return BYTES_UNIT + " */" + totalLength;
    }

    // Spring resolves both bounds against the length, so a suffix arrives already turned into
    // absolute offsets. It does NOT reject a range that falls outside the object: asking for
    // bytes=5000-6000 of a 1000-byte object answers start=5000, end=999 — a backwards interval.
    // That inversion is precisely the unsatisfiable case, so it is detected here rather than
    // handed to ByteRange, whose constructor would reject it as a programming error instead.
    private static @Nullable ByteRange toByteRange(final HttpRange range, final long totalLength) {

        final long safeLength = Math.max(totalLength, 1L);
        final long start = range.getRangeStart(safeLength);
        final long end = range.getRangeEnd(safeLength);

        if (start > end) {

            return null;
        }

        return ByteRange.of(start, end);
    }
}

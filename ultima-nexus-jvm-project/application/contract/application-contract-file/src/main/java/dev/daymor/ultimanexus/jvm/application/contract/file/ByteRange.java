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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import org.jspecify.annotations.Nullable;

/**
 * A vendor-neutral byte interval requested from a stored object.
 *
 * <p>
 * The carrier that lets a caller ask a {@link FileStoragePort} for part of an
 * object instead of the whole of it, so that seeking in a large media file
 * transfers only the bytes actually played. It models the three forms RFC 9110
 * defines for a single range, and deliberately models only one range: a
 * multi-range request answers {@code multipart/byteranges}, which media players
 * do not send and which would oblige every backend to compose a multipart body.
 * </p>
 *
 * <p>
 * The interval is inclusive at both ends, matching the wire format, and
 * {@code lastByte} is {@code null} for an open-ended request. A suffix request
 * ({@code bytes=-500}, the trailing bytes) is expressed with a {@code null}
 * {@code firstByte}; {@link #resolve(long)} turns it into absolute
 * coordinates once the object's length is known, because only the backend can
 * answer what "the last 500 bytes" means. That method answers {@code null}
 * for a range falling outside the object, leaving the caller to raise
 * whatever unsatisfiable-range signal its transport expects — the contract
 * itself stays free of any HTTP vocabulary.
 * </p>
 *
 * {@snippet :
 *
 * final ByteRange range = ByteRange.of(0L, 1023L);
 * final ByteRange resolved = range.resolve(fileSize);
 *
 * try (FileContent content = fileStoragePort.retrieve(ref, resolved)) {
 *
 *     content.content().transferTo(responseOutputStream);
 * }
 * }
 *
 * @param  firstByte the inclusive first byte offset, or {@code null} for a
 *                   suffix request.
 * @param  lastByte  the inclusive last byte offset, or {@code null} when the
 *                   range runs to the end of the object.
 * @author           Malcolm Rozé
 * @see              FileStoragePort
 * @since            0.9.0
 */
public record ByteRange(@Nullable Long firstByte, @Nullable Long lastByte) {

    /**
     * Canonical constructor rejecting intervals no object could satisfy.
     *
     * @param  firstByte                the inclusive first byte offset.
     * @param  lastByte                 the inclusive last byte offset.
     * @throws IllegalArgumentException when both bounds are absent, when either
     *                                  bound is negative, or when the interval
     *                                  runs backwards.
     */
    public ByteRange {

        if (firstByte == null && lastByte == null) {

            throw new IllegalArgumentException("A byte range needs at least one bound");
        }

        if (firstByte != null && firstByte < 0) {

            throw new IllegalArgumentException("A byte range cannot start before zero: " + firstByte);
        }

        if (lastByte != null && lastByte < 0) {

            throw new IllegalArgumentException("A byte range cannot end before zero: " + lastByte);
        }

        if (firstByte != null && lastByte != null && lastByte < firstByte) {

            throw new IllegalArgumentException("A byte range cannot run backwards: " + firstByte + '-' + lastByte);
        }
    }

    /**
     * Creates a closed range covering both offsets.
     *
     * @param  firstByte the inclusive first byte offset.
     * @param  lastByte  the inclusive last byte offset.
     * @return           the range, never {@code null}.
     */
    public static ByteRange of(final long firstByte, final long lastByte) {

        return new ByteRange(firstByte, lastByte);
    }

    /**
     * Creates an open-ended range running to the end of the object.
     *
     * @param  firstByte the inclusive first byte offset.
     * @return           the range, never {@code null}.
     */
    public static ByteRange from(final long firstByte) {

        return new ByteRange(firstByte, null);
    }

    /**
     * Creates a suffix range covering the object's trailing bytes.
     *
     * @param  suffixLength the number of trailing bytes wanted.
     * @return              the range, never {@code null}.
     */
    public static ByteRange suffix(final long suffixLength) {

        return new ByteRange(null, suffixLength);
    }

    /**
     * Whether this range asks for the object's trailing bytes.
     *
     * @return {@code true} when the range is a suffix request.
     */
    public boolean isSuffix() {

        return firstByte == null;
    }

    /**
     * Resolves this range against a known object length.
     *
     * <p>
     * Turns a suffix or open-ended request into absolute inclusive
     * coordinates, and clamps a last byte that runs past the object's end —
     * RFC 9110 requires a range overhanging the end to be satisfied up to the
     * end rather than rejected. A suffix longer than the object resolves to
     * the whole object for the same reason.
     * </p>
     *
     * @param  totalLength              the object's full length in bytes.
     * @return                          an equivalent range with both bounds
     *                                  set, or {@code null} when the range
     *                                  falls entirely outside the object.
     * @throws IllegalArgumentException when the length is negative.
     */
    public @Nullable ByteRange resolve(final long totalLength) {

        if (totalLength < 0) {

            throw new IllegalArgumentException("An object cannot have a negative length: " + totalLength);
        }

        if (isSuffix()) {

            return resolveSuffix(totalLength);
        }

        return resolveOffsets(totalLength);
    }

    private @Nullable ByteRange resolveSuffix(final long totalLength) {

        if (lastByte == null || lastByte == 0) {

            return null;
        }
        final long suffixLength = lastByte;

        return new ByteRange(Math.max(0L, totalLength - suffixLength), totalLength - 1);
    }

    private @Nullable ByteRange resolveOffsets(final long totalLength) {

        final long lastOffset = totalLength - 1;
        final long start = firstByteOrStart();

        if (start > lastOffset) {

            return null;
        }
        long end = lastOffset;

        if (lastByte != null) {

            end = Math.min(lastByte, lastOffset);
        }

        return new ByteRange(start, end);
    }

    /**
     * The first byte offset, treating an absent bound as the object's start.
     *
     * @return the inclusive first byte offset.
     */
    public long firstByteOrStart() {

        if (firstByte == null) {

            return 0L;
        }

        return firstByte;
    }

    /**
     * The number of bytes this range covers, once resolved.
     *
     * @return                       the byte count.
     * @throws IllegalStateException when either bound is still absent.
     */
    public long length() {

        if (firstByte == null || lastByte == null) {

            throw new IllegalStateException("An unresolved range has no length; call resolve(long) first");
        }

        return lastByte - firstByte + 1;
    }
}

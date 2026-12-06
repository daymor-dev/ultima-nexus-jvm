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

package dev.daymor.ultimanexus.jvm.application.exception;

import java.io.Serial;

import org.jspecify.annotations.Nullable;

/**
 * Exception indicating that a caller asked for a byte range that lies wholly
 * outside the object it was requested against.
 *
 * <p>
 * Raised by a download endpoint when the inbound {@code Range} header resolves
 * to no overlap with the stored object — a first byte at or past the object's
 * end, or a zero-length suffix. A range that merely overhangs the end is
 * <em>not</em> an error: RFC 9110 requires it to be satisfied up to the last
 * byte, so that case clamps silently and never reaches this exception.
 * </p>
 *
 * <p>
 * Carries the fixed error code {@code "range_not_satisfiable"} and is
 * translated into an HTTP 416 Range Not Satisfiable by the adapter layer. A
 * conforming response also carries {@code Content-Range: bytes} followed by the
 * object's length, which is why {@link #getTotalLength()} keeps that length on
 * the exception rather than discarding it.
 * </p>
 *
 * {@snippet :
 *
 * final ByteRange resolved = requested.resolve(size);
 *
 * if (resolved == null) {
 *
 *     throw new RangeNotSatisfiableException("Requested range lies outside the object", size);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseException
 * @since  0.9.0
 */
public class RangeNotSatisfiableException extends BaseException {

    @Serial
    private static final long serialVersionUID = 7_364_512_908_774_310_255L;

    /** The error code every instance carries. */
    private static final String CODE = "range_not_satisfiable";

    /** The full length of the object the range was requested against. */
    private final long totalLength;

    /**
     * Constructs a new RangeNotSatisfiableException with the given message and
     * object length.
     *
     * @param message     The error message.
     * @param totalLength The full length of the object in bytes.
     */
    public RangeNotSatisfiableException(final String message, final long totalLength) {

        this(message, totalLength, null);
    }

    /**
     * Constructs a new RangeNotSatisfiableException with the given message,
     * object length, and throwable cause.
     *
     * @param message     The error message.
     * @param totalLength The full length of the object in bytes.
     * @param cause       The cause of the exception as a Throwable, can be
     *                    null.
     */
    public RangeNotSatisfiableException(final String message, final long totalLength, @Nullable final Throwable cause) {

        super(CODE, message, cause);
        this.totalLength = totalLength;
    }

    /**
     * The full length of the object the unsatisfiable range was requested
     * against.
     *
     * <p>
     * A conforming 416 response echoes this in a {@code Content-Range: bytes
     * &#42;/&lt;length&gt;} header so the client can retry with a range that
     * fits, which is the whole reason the value survives on the exception.
     * </p>
     *
     * {@snippet :
     *
     * catch (final RangeNotSatisfiableException exception) {
     *
     *     response.setHeader("Content-Range", "bytes " + '*' + '/' + exception.getTotalLength());
     * }
     * }
     *
     * @return The object's full length in bytes.
     */
    public long getTotalLength() {

        return totalLength;
    }
}

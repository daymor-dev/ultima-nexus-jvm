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

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.exception.FileSizeExceededException;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedFileTypeException;

/**
 * The content types and maximum size an upload must satisfy.
 *
 * <p>
 * Declaring a limit and not enforcing it is worse than declaring nothing: the
 * documentation promises a rejection the caller never receives, and the store
 * accepts whatever arrives. So both checks live here, in the neutral contract,
 * and every transport that accepts an upload applies the same ones.
 * </p>
 *
 * <p>
 * An empty type list accepts anything and a non-positive size is unbounded,
 * which is what an entity that declares neither means. A declared type list is
 * matched case-insensitively and ignores parameters, so
 * {@code audio/mpeg; charset=binary} matches {@code audio/mpeg}, and an entry
 * ending in {@code /*} matches any subtype of that group.
 * </p>
 *
 * {@snippet :
 * FileUploadLimits limits = FileUploadLimits.of(List.of("audio/*"), 25_000_000L);
 *
 * limits.rejectUnsupportedType("audio/mpeg");  // passes
 * limits.rejectUnsupportedType("text/html");   // throws UnsupportedFileTypeException
 * }
 *
 * @author Malcolm Rozé
 * @see    FileSizeExceededException
 * @see    UnsupportedFileTypeException
 * @since  0.9.0
 */
public final class FileUploadLimits {

    /** Accepts any type at any size, for an entity that declares neither. */
    private static final FileUploadLimits ANY_UPLOAD = new FileUploadLimits(List.of(), 0L);

    /** The suffix marking an entry that matches a whole type group. */
    private static final String SUBTYPE_WILDCARD = "/*";

    /** Separates a media type from its parameters. */
    private static final char PARAMETER_SEPARATOR = ';';

    /** The accepted content types, empty when any is accepted. */
    private final List<String> contentTypes;

    /** The maximum accepted byte count, non-positive when unbounded. */
    private final long ceilingBytes;

    private FileUploadLimits(final List<String> contentTypes, final long ceilingBytes) {

        this.contentTypes = contentTypes;
        this.ceilingBytes = ceilingBytes;
    }

    /**
     * Returns the limits accepting any type at any size.
     *
     * @return the unrestricted limits.
     */
    public static FileUploadLimits unrestricted() {

        return ANY_UPLOAD;
    }

    /**
     * Returns the limits an entity declared.
     *
     * @param  contentTypes the accepted content types, empty to accept any.
     * @param  maximumBytes the maximum accepted byte count, non-positive for
     *                      unbounded.
     * @return              the limits.
     */
    public static FileUploadLimits of(final List<String> contentTypes, final long maximumBytes) {

        Objects.requireNonNull(contentTypes, "contentTypes");

        if (contentTypes.isEmpty() && maximumBytes <= 0L) {

            return ANY_UPLOAD;
        }

        return new FileUploadLimits(List.copyOf(contentTypes), maximumBytes);
    }

    /**
     * Whether any check would reject something.
     *
     * @return {@code true} when a type list or a size ceiling was declared.
     */
    public boolean declared() {

        return !contentTypes.isEmpty() || ceilingBytes > 0L;
    }

    /**
     * Returns the maximum accepted byte count, or {@code 0} when unbounded.
     *
     * @return the ceiling.
     */
    public long maximumBytes() {

        return ceilingBytes;
    }

    /**
     * Rejects a content type the entity does not accept.
     *
     * @param  contentType                  the type the upload declared.
     * @throws UnsupportedFileTypeException when the type is not accepted.
     */
    public void rejectUnsupportedType(final String contentType) {

        if (contentTypes.isEmpty() || accepts(contentType)) {

            return;
        }

        throw new UnsupportedFileTypeException(contentType, contentTypes);
    }

    /**
     * Rejects an upload that has exceeded the declared ceiling.
     *
     * <p>
     * Called as the bytes pass rather than once at the end, because a caller
     * that declares no length or an untrue one would otherwise have the whole
     * body streamed into the store before anything noticed.
     * </p>
     *
     * @param  uploadedBytes             the count so far.
     * @throws FileSizeExceededException when the count is past the ceiling.
     */
    public void rejectOversized(final long uploadedBytes) {

        if (ceilingBytes <= 0L || uploadedBytes <= ceilingBytes) {

            return;
        }

        throw new FileSizeExceededException(uploadedBytes, ceilingBytes);
    }

    private boolean accepts(final String contentType) {

        final String declared = bare(contentType);

        for (final String accepted: contentTypes) {

            if (matches(bare(accepted), declared)) {

                return true;
            }
        }
        return false;
    }

    private static boolean matches(final String accepted, final String declared) {

        if (!accepted.endsWith(SUBTYPE_WILDCARD)) {

            return accepted.equals(declared);
        }
        final String group = accepted.substring(0, accepted.length() - 1);

        return declared.startsWith(group);
    }

    private static String bare(final String contentType) {

        final int parameters = contentType.indexOf(PARAMETER_SEPARATOR);
        final String withoutParameters;

        if (parameters < 0) {

            withoutParameters = contentType;
        } else {

            withoutParameters = contentType.substring(0, parameters);
        }

        return withoutParameters.trim().toLowerCase(Locale.ROOT);
    }
}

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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.FileSizeExceededException;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedFileTypeException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FileUploadLimits}.
 */
class FileUploadLimitsTest {

    /** A type the entity never declares. */
    private static final String REFUSED_TYPE = "text/html";

    /** A declared audio type. */
    private static final String MPEG = "audio/mpeg";

    /** A second declared audio type. */
    private static final String FLAC = "audio/flac";

    /** A declared ceiling. */
    private static final long CEILING = 1_000L;

    @Test
    @DisplayName("Should accept anything when the entity declared no limits")
    void shouldAcceptAnythingWhenNothingWasDeclared() {

        final FileUploadLimits limits = FileUploadLimits.unrestricted();

        assertThat(limits.declared()).isFalse();
        assertThatCode(() -> limits.rejectUnsupportedType(REFUSED_TYPE)).doesNotThrowAnyException();
        assertThatCode(() -> limits.rejectOversized(Long.MAX_VALUE)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Should refuse a content type outside the declared list")
    void shouldRefuseTheContentTypeOutsideTheDeclaredList() {

        final FileUploadLimits limits = FileUploadLimits.of(List.of(MPEG), 0L);

        assertThatCode(() -> limits.rejectUnsupportedType(MPEG)).doesNotThrowAnyException();
        assertThatThrownBy(() -> limits.rejectUnsupportedType(REFUSED_TYPE))
            .isInstanceOf(UnsupportedFileTypeException.class)
            .hasMessageContaining(MPEG);
    }

    @Test
    @DisplayName("Should ignore parameters and case when matching a content type")
    void shouldIgnoreParametersAndCaseWhenMatchingTheContentType() {

        final FileUploadLimits limits = FileUploadLimits.of(List.of(MPEG), 0L);

        // A browser sends the charset alongside the type, and a refusal over a parameter nobody
        // declared would reject a file that is exactly the accepted type.
        assertThatCode(() -> limits.rejectUnsupportedType("Audio/MPEG; charset=binary")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Should accept any subtype of a declared group wildcard")
    void shouldAcceptAnySubtypeOfTheDeclaredGroupWildcard() {

        final FileUploadLimits limits = FileUploadLimits.of(List.of("image/*"), 0L);

        assertThatCode(() -> limits.rejectUnsupportedType("image/webp")).doesNotThrowAnyException();
        assertThatThrownBy(() -> limits.rejectUnsupportedType("video/mp4"))
            .isInstanceOf(UnsupportedFileTypeException.class);
    }

    @Test
    @DisplayName("Should refuse an upload only once it passes the ceiling")
    void shouldRefuseAnUploadOnlyOnceItPassesTheCeiling() {

        final FileUploadLimits limits = FileUploadLimits.of(List.of(), CEILING);

        assertThatCode(() -> limits.rejectOversized(CEILING)).doesNotThrowAnyException();
        assertThatThrownBy(() -> limits.rejectOversized(CEILING + 1)).isInstanceOf(FileSizeExceededException.class)
            .hasMessageContaining(String.valueOf(CEILING));
    }

    @Test
    @DisplayName("Should carry the accepted list and the ceiling on the refusal")
    void shouldCarryTheAcceptedListAndTheCeilingOnTheRefusal() {

        final FileUploadLimits limits = FileUploadLimits.of(List.of(FLAC), CEILING);

        assertThat(limits.declared()).isTrue();
        assertThat(limits.maximumBytes()).isEqualTo(CEILING);
        assertThatThrownBy(() -> limits.rejectUnsupportedType("text/plain"))
            .isInstanceOf(UnsupportedFileTypeException.class)
            .extracting(thrown -> ((UnsupportedFileTypeException) thrown).getAcceptedTypes())
            .isEqualTo(List.of(FLAC));
        assertThatThrownBy(() -> limits.rejectOversized(CEILING * 2)).isInstanceOf(FileSizeExceededException.class)
            .extracting(thrown -> ((FileSizeExceededException) thrown).getMaximumBytes())
            .isEqualTo(CEILING);
    }
}

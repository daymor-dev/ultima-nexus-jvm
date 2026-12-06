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

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link UnsupportedFileTypeException}: the message a refusal carries.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class UnsupportedFileTypeExceptionTest {

    /** What the content check found. */
    private static final String NO_AUDIO = "the bytes hold no audio stream";

    /** The tool that failed. */
    private static final String PROBE = "ffprobe";

    /** The type the upload declared. */
    private static final String DECLARED = "audio/mpeg";

    /** The one type the attachment accepts. */
    private static final String ACCEPTED = "audio/*";

    @Test
    void shouldNameTheDeclaredAndTheAcceptedTypes() {

        // Act
        final UnsupportedFileTypeException refusal = new UnsupportedFileTypeException(DECLARED, List.of(ACCEPTED));

        // Assert
        assertThat(refusal.getMessage()).isEqualTo("Content type 'audio/mpeg' is not accepted. Accepted: audio/*.");
        assertThat(refusal.getAcceptedTypes()).containsExactly(ACCEPTED);
    }

    @Test
    void shouldSayWhyTheBytesAreRefusedWhenTheDeclaredTypeIsNotTheProblem() {

        // Act
        final UnsupportedFileTypeException refusal
            = new UnsupportedFileTypeException(DECLARED, List.of(ACCEPTED), NO_AUDIO, new IllegalStateException(PROBE));

        // Assert
        assertThat(refusal.getMessage()).contains(NO_AUDIO).contains("'audio/mpeg'").endsWith("Accepted: audio/*.");
        assertThat(refusal.getCause()).hasMessage(PROBE);
        assertThat(refusal.getAcceptedTypes()).containsExactly(ACCEPTED);
    }
}

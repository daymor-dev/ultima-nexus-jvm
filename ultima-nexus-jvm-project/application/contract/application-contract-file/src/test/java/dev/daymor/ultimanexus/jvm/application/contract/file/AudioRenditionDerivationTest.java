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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.AudioRendition;
import dev.daymor.ultimanexus.jvm.annotation.AudioRenditions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link AudioRenditionDerivation}, against a fake renderer.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AudioRenditionDerivationTest {

    /** The one variant the test class declares. */
    private static final String VARIANT = "stream.m4a";

    /** The media type of a rendition. */
    private static final String MEDIA_TYPE = "audio/mp4";

    /** A payload byte. */
    private static final byte PAYLOAD = 9;

    /** The upload every test derives from. */
    private static final UploadedFile SOURCE = UploadedFile.ofBytes("a.flac", "audio/flac", new byte[] {
        1, 2, 3
    });

    @Test
    void shouldHandTheUploadAndTheDeclaredSetToTheRenderer() {

        // Arrange
        final List<AudioRenditionSpec> seen = new ArrayList<>();
        final AudioRenditionPort renderer = (source, spec) -> {

            seen.add(spec);
            return List.of(new DerivedFile(VARIANT, MEDIA_TYPE, new byte[] {
                PAYLOAD
            }));
        };

        // Act
        final List<DerivedFile> derived = new Streams(renderer).derive(SOURCE);

        // Assert
        assertThat(derived).extracting(DerivedFile::name).containsExactly(VARIANT);
        assertThat(seen).singleElement().satisfies(spec -> assertThat(spec.variants()).containsExactly(VARIANT));
    }

    @Test
    void shouldReadTheDeclarationOfTheSuperclass() {

        // Act
        final AudioRenditionDerivation derivation = new Substream((source, spec) -> List.of());

        // Assert
        assertThat(derivation.spec().variants()).containsExactly(VARIANT);
    }

    @Test
    void shouldRefuseToBeCreatedWithoutDeclaration() {

        // Act / Assert
        assertThatThrownBy(() -> new Undeclared((source, spec) -> List.of()))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRefuseRendererAnsweringTwoFilesOfOneName() {

        // Arrange
        final DerivedFile file = new DerivedFile(VARIANT, MEDIA_TYPE, new byte[] {
            1
        });
        final AudioRenditionDerivation derivation = new Streams((source, spec) -> List.of(file, file));

        // Act / Assert
        assertThatThrownBy(() -> derivation.derive(SOURCE)).isInstanceOf(IllegalStateException.class);
    }

    @AudioRenditions(@AudioRendition(name = "stream"))
    private static class Streams extends AudioRenditionDerivation {

        Streams(final AudioRenditionPort renderer) {

            super(renderer);
        }
    }

    private static final class Substream extends Streams {

        Substream(final AudioRenditionPort renderer) {

            super(renderer);
        }
    }

    private static final class Undeclared extends AudioRenditionDerivation {

        Undeclared(final AudioRenditionPort renderer) {

            super(renderer);
        }
    }
}

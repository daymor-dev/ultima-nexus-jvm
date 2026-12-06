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
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.AudioCodec;
import dev.daymor.ultimanexus.jvm.annotation.AudioContainer;
import dev.daymor.ultimanexus.jvm.annotation.AudioRendition;
import dev.daymor.ultimanexus.jvm.annotation.AudioRenditions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link AudioRenditionSpec}: what it reads from a declaration and what it refuses.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AudioRenditionSpecTest {

    /** A bitrate inside the accepted range. */
    private static final int BITRATE = 64;

    /** A second bitrate inside the accepted range. */
    private static final int OTHER_BITRATE = 96;

    /** The bitrate the preview declares. */
    private static final int PREVIEW_BITRATE = 48;

    /** One bitrate below the accepted range. */
    private static final int TOO_LOW = AudioRendition.MIN_BITRATE_KBPS - 1;

    /** One bitrate above the accepted range. */
    private static final int TOO_HIGH = AudioRendition.MAX_BITRATE_KBPS + 1;

    /** A sample rate above the accepted ceiling. */
    private static final int TOO_FAST = 96_000;

    /** A channel count above stereo. */
    private static final int SURROUND = 3;

    /** The message of a refused value. */
    private static final Class<IllegalArgumentException> REFUSED = IllegalArgumentException.class;

    private static AudioRenditionSpec.Rendition rendition(final String name, final int bitrate) {

        return new AudioRenditionSpec.Rendition(name, AudioCodec.AAC, AudioContainer.MP4,
            new AudioRenditionSpec.Encoding(bitrate, 2, AudioRendition.DEFAULT_MAX_SAMPLE_RATE), false, false);
    }

    @Test
    void shouldReadTheDeclaredRenditionsInOrderWhenTheClassIsAnnotated() {

        // Act
        final AudioRenditionSpec spec = AudioRenditionSpec.of(Declared.class);

        // Assert
        assertThat(spec.variants()).containsExactly("stream.m4a", "preview.m4a");
        assertThat(spec.renditions().get(1)).returns(PREVIEW_BITRATE, AudioRenditionSpec.Rendition::bitrateKbps)
            .returns(1, AudioRenditionSpec.Rendition::channels)
            .returns(false, AudioRenditionSpec.Rendition::keepMetadata);
    }

    @Test
    void shouldDefaultToStereoAacAtTheDefaultBitrateWhenOnlyNameIsDeclared() {

        // Act
        final AudioRenditionSpec.Rendition stream = AudioRenditionSpec.of(Declared.class).renditions().getFirst();

        // Assert
        assertThat(stream).returns(AudioRendition.DEFAULT_BITRATE_KBPS, AudioRenditionSpec.Rendition::bitrateKbps)
            .returns(2, AudioRenditionSpec.Rendition::channels)
            .returns(AudioRendition.DEFAULT_MAX_SAMPLE_RATE, AudioRenditionSpec.Rendition::maxSampleRate);
    }

    @Test
    void shouldRefuseClassWithoutTheAnnotation() {

        // Act / Assert
        assertThatThrownBy(() -> AudioRenditionSpec.of(String.class)).isInstanceOf(REFUSED)
            .hasMessageContaining("@AudioRenditions");
    }

    @Test
    void shouldRefuseTwoRenditionsOfTheSameName() {

        // Act / Assert
        assertThatThrownBy(
            () -> new AudioRenditionSpec(List.of(rendition("a", BITRATE), rendition("a", OTHER_BITRATE))))
            .isInstanceOf(REFUSED)
            .hasMessageContaining("listed twice");
    }

    @Test
    void shouldRefuseAnEmptySet() {

        // Act / Assert
        assertThatThrownBy(() -> new AudioRenditionSpec(List.of())).isInstanceOf(REFUSED);
    }

    @Test
    void shouldRefuseMoreRenditionsThanTheMaximum() {

        // Arrange
        final List<AudioRenditionSpec.Rendition> many = IntStream.rangeClosed(1, AudioRenditionSpec.MAX_RENDITIONS + 1)
            .mapToObj(index -> rendition("r" + index, BITRATE))
            .toList();

        // Act / Assert
        assertThatThrownBy(() -> new AudioRenditionSpec(many)).isInstanceOf(REFUSED);
    }

    @Test
    void shouldRefuseNamesThatCouldEscapeTheWorkingDirectoryOrBeReadAsOptions() {

        // Act / Assert
        assertThatThrownBy(() -> rendition("../etc", BITRATE)).isInstanceOf(REFUSED);
        assertThatThrownBy(() -> rendition("Upper", BITRATE)).isInstanceOf(REFUSED);
        assertThatThrownBy(() -> rendition("a b", BITRATE)).isInstanceOf(REFUSED);
        assertThatThrownBy(() -> rendition("-flag", BITRATE)).isInstanceOf(REFUSED);
        assertThatThrownBy(() -> rendition("", BITRATE)).isInstanceOf(REFUSED);
    }

    @Test
    void shouldRefuseBitratesOutOfRange() {

        // Act / Assert
        assertThatThrownBy(() -> rendition("ok", TOO_LOW)).isInstanceOf(REFUSED);
        assertThatThrownBy(() -> rendition("ok", TOO_HIGH)).isInstanceOf(REFUSED);
    }

    @Test
    void shouldRefuseChannelCountsAndSampleRatesOutOfRange() {

        // Act / Assert
        assertThatThrownBy(
            () -> new AudioRenditionSpec.Encoding(BITRATE, SURROUND, AudioRendition.DEFAULT_MAX_SAMPLE_RATE))
            .isInstanceOf(REFUSED);
        assertThatThrownBy(() -> new AudioRenditionSpec.Encoding(BITRATE, 2, TOO_FAST)).isInstanceOf(REFUSED);
    }

    @AudioRenditions({
        @AudioRendition(name = "stream"), @AudioRendition(name = "preview", bitrateKbps = PREVIEW_BITRATE, channels = 1)
    })
    private static final class Declared {

    }
}

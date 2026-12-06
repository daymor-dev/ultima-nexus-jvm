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

package dev.daymor.ultimanexus.jvm.infrastructure.file.audio.ffmpeg;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AudioProbe}: reading ffprobe's flat report, including a hostile one.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AudioProbeTest {

    /** A sample rate. */
    private static final int RATE = 44_100;

    /** The container's playing time in seconds. */
    private static final double CONTAINER_SECONDS = 3.0;

    /** A playing time in seconds. */
    private static final double SECONDS = 12.5;

    @Test
    void shouldReadTheFirstAudioStreamAndTheStreamDuration() {

        // Arrange
        final String report = """
                              streams.stream.0.codec_name="flac"
                              streams.stream.0.sample_rate="44100"
                              streams.stream.0.channels=2
                              streams.stream.0.duration="12.500000"
                              format.duration="99.000000"
                              """;

        // Act
        final Optional<AudioProbe> probe = AudioProbe.parse(report);

        // Assert
        assertThat(probe).hasValueSatisfying(read -> assertThat(read).returns("flac", AudioProbe::codec)
            .returns(2, AudioProbe::channels)
            .returns(RATE, AudioProbe::sampleRate)
            .returns(SECONDS, AudioProbe::durationSeconds));
    }

    @Test
    void shouldFallBackToTheContainerDurationWhenTheStreamHasNone() {

        // Arrange
        final String report
            = "streams.stream.0.codec_name=\"mp3\"\nstreams.stream.0.duration=\"N/A\"\nformat.duration=\"3.0\"\n";

        // Act
        final Optional<AudioProbe> probe = AudioProbe.parse(report);

        // Assert
        assertThat(probe).hasValueSatisfying(read -> assertThat(read.durationSeconds()).isEqualTo(CONTAINER_SECONDS));
    }

    @Test
    void shouldAnswerEmptyWhenThereIsNoAudioStream() {

        // Act / Assert
        assertThat(AudioProbe.parse("format.duration=\"3.0\"\n")).isEmpty();
        assertThat(AudioProbe.parse("")).isEmpty();
    }

    @Test
    void shouldReadUnknownNumbersAsZeroNeverAsTheTextTheyCarry() {

        // Arrange
        final String report = "streams.stream.0.codec_name=\"aac\"\nstreams.stream.0.channels=\"2 -y /tmp/x\"\n"
            + "streams.stream.0.sample_rate=\"N/A\"\nstreams.stream.0.duration=\"NaN\"\nformat.duration=\"-5\"\n";

        // Act
        final Optional<AudioProbe> probe = AudioProbe.parse(report);

        // Assert
        assertThat(probe).hasValueSatisfying(read -> assertThat(read).returns(0, AudioProbe::channels)
            .returns(0, AudioProbe::sampleRate)
            .returns(false, AudioProbe::durationKnown));
    }
}

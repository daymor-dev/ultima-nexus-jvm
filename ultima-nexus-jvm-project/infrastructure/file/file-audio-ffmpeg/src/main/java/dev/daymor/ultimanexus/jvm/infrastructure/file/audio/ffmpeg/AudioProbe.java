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

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * What ffprobe reported about the first audio stream of a file.
 *
 * <p>
 * Parsed from ffprobe's {@code flat} writer, whose keys carry their section ({@code streams.stream.0.codec_name},
 * {@code format.duration}), so the stream's duration and the container's cannot be mistaken for one another.
 * A number ffprobe could not determine ({@code N/A}) or left out is unknown, stored as zero, which every
 * comparison the caller makes treats as "unknown", never as "fine".
 * </p>
 *
 * @param  codec           the stream's codec name, lower case, such as {@code aac}.
 * @param  channels        the channel count, or {@code 0} when unknown.
 * @param  sampleRate      the sample rate in hertz, or {@code 0} when unknown.
 * @param  durationSeconds the playing time, or {@code 0} when unknown.
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
record AudioProbe(String codec, int channels, int sampleRate, double durationSeconds) {

    /** The key of the first audio stream's codec. */
    private static final String CODEC_KEY = "streams.stream.0.codec_name";

    /** The key of the first audio stream's channel count. */
    private static final String CHANNELS_KEY = "streams.stream.0.channels";

    /** The key of the first audio stream's sample rate. */
    private static final String SAMPLE_RATE_KEY = "streams.stream.0.sample_rate";

    /** The key of the first audio stream's duration. */
    private static final String STREAM_DURATION_KEY = "streams.stream.0.duration";

    /** The key of the container's duration. */
    private static final String FORMAT_DURATION_KEY = "format.duration";

    /** The most a number in the report may have as characters before it is not read. */
    private static final int MAX_NUMBER_LENGTH = 24;

    /**
     * Reads ffprobe's report.
     *
     * @param  report ffprobe's standard output.
     * @return        what it says about the first audio stream, or empty when the file holds none.
     */
    static Optional<AudioProbe> parse(final String report) {

        final Map<String, String> reported = new HashMap<>();

        for (final String line: report.lines().toList()) {

            final int separator = line.indexOf('=');

            if (separator > 0) {

                reported.put(line.substring(0, separator).trim(), unquoted(line.substring(separator + 1).trim()));
            }
        }
        final String codec = reported.getOrDefault(CODEC_KEY, "").toLowerCase(Locale.ROOT);

        if (codec.isEmpty()) {

            return Optional.empty();
        }
        final double streamDuration = decimal(reported.get(STREAM_DURATION_KEY));
        double duration = streamDuration;

        if (duration <= 0) {

            duration = decimal(reported.get(FORMAT_DURATION_KEY));
        }

        return Optional.of(
            new AudioProbe(codec, whole(reported.get(CHANNELS_KEY)), whole(reported.get(SAMPLE_RATE_KEY)), duration));
    }

    /**
     * Whether the playing time is known.
     *
     * @return whether the probe reported a positive duration.
     */
    boolean durationKnown() {

        return durationSeconds > 0;
    }

    private static String unquoted(final String value) {

        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {

            return value.substring(1, value.length() - 1);
        }

        return value;
    }

    private static int whole(final @Nullable String value) {

        if (value == null || value.length() > MAX_NUMBER_LENGTH) {

            return 0;
        }

        try {

            final int parsed = Integer.parseInt(value);

            return Math.max(parsed, 0);
        } catch (final NumberFormatException unknown) {

            return 0;
        }
    }

    private static double decimal(final @Nullable String value) {

        double parsed = 0;

        if (value != null && value.length() <= MAX_NUMBER_LENGTH) {

            try {

                parsed = Double.parseDouble(value);
            } catch (final NumberFormatException unknown) {

                parsed = 0;
            }
        }

        if (Double.isFinite(parsed)) {

            return Math.max(parsed, 0);
        }

        return 0;
    }
}

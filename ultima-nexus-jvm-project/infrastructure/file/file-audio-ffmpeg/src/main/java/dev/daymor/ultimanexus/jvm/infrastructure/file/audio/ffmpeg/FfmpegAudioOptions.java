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

import java.time.Duration;
import java.util.Objects;

/**
 * Which ffmpeg renders audio and the limits it runs under.
 *
 * {@snippet :
 *
 * FfmpegAudioOptions options = FfmpegAudioOptions.defaults();
 * }
 *
 * @param  executable     the ffmpeg to run: a path, or a name looked up on the {@code PATH}. The
 *                        {@code ffprobe} installed beside it inspects the upload.
 * @param  timeout        the longest the encoding run may take; past it ffmpeg is killed and the conversion
 *                        is retried by the queue.
 * @param  probeTimeout   the longest an inspection may take; a header read that takes longer is not a
 *                        header.
 * @param  maxDuration    the longest input that is encoded; a longer one is refused before any encoding.
 * @param  maxOutputBytes the most bytes one rendition may be; a rendition that would be larger is refused.
 *                        A rendition is a file on disk, so this bounds disk use, not heap.
 * @param  threads        the threads ffmpeg may use for one run; {@code 1} keeps a conversion from taking
 *                        every core of a host that also serves requests.
 * @author                Malcolm Rozé
 * @see                   FfmpegAudioRenditions
 * @since                 0.9.0
 */
public record FfmpegAudioOptions(
    String executable, Duration timeout, Duration probeTimeout, Duration maxDuration, long maxOutputBytes,
    int threads) {

    /** The ffmpeg run unless another is named: the one found on the {@code PATH}. */
    public static final String DEFAULT_EXECUTABLE = "ffmpeg";

    /**
     * The longest an encoding run may take unless another bound is set: eight minutes, under the ten a background
     * derivation job is allowed, so a run that is too slow is stopped and reported by the renderer, not cut off by the
     * job deadline.
     */
    public static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(8);

    /** The longest an inspection may take unless another bound is set. */
    public static final Duration DEFAULT_PROBE_TIMEOUT = Duration.ofSeconds(30);

    /** The longest input encoded unless another bound is set: three hours. */
    public static final Duration DEFAULT_MAX_DURATION = Duration.ofHours(3);

    /** The most bytes one rendition may be unless another bound is set: 128 MiB. */
    public static final long DEFAULT_MAX_OUTPUT_BYTES = 128L * 1024 * 1024;

    /** The threads one run may use unless another bound is set. */
    public static final int DEFAULT_THREADS = 1;

    /** The fewest threads a run may use. */
    private static final int MIN_THREADS = 1;

    /** The name of ffmpeg's header reader, installed beside it. */
    private static final String PROBE = "ffprobe";

    /**
     * Canonical constructor refusing options ffmpeg could not run with.
     *
     * @param executable     the ffmpeg to run.
     * @param timeout        the longest an encoding run may take.
     * @param probeTimeout   the longest an inspection may take.
     * @param maxDuration    the longest input encoded.
     * @param maxOutputBytes the most bytes one rendition may be.
     * @param threads        the threads one run may use.
     */
    public FfmpegAudioOptions {

        Objects.requireNonNull(executable, "executable");
        Objects.requireNonNull(timeout, "timeout");
        Objects.requireNonNull(probeTimeout, "probeTimeout");
        Objects.requireNonNull(maxDuration, "maxDuration");

        if (executable.isBlank()) {

            throw new IllegalArgumentException("The ffmpeg executable is a path or a program name, not blank.");
        }

        if (executable.startsWith("-")) {

            throw new IllegalArgumentException(
                "The ffmpeg executable is a path or a program name, not an option: " + executable);
        }
        requirePositive("encoding timeout", timeout);
        requirePositive("probe timeout", probeTimeout);
        requirePositive("maximum duration", maxDuration);

        if (maxOutputBytes <= 0) {

            throw new IllegalArgumentException("The maximum rendition size is positive: " + maxOutputBytes);
        }

        if (threads < MIN_THREADS) {

            throw new IllegalArgumentException("ffmpeg uses at least one thread: " + threads);
        }
    }

    private static void requirePositive(final String what, final Duration value) {

        if (value.isNegative() || value.isZero()) {

            throw new IllegalArgumentException("The audio " + what + " is positive: " + value);
        }
    }

    /**
     * The ffprobe shipped beside the ffmpeg to run: the same name or path, with {@code ffmpeg} in its file name
     * read as {@code ffprobe}.
     *
     * @return the ffprobe to run.
     */
    public String probeExecutable() {

        final int nameStart = Math.max(executable.lastIndexOf('/'), executable.lastIndexOf('\\')) + 1;
        final String name = executable.substring(nameStart);

        if (!name.contains(DEFAULT_EXECUTABLE)) {

            return executable.substring(0, nameStart) + PROBE;
        }

        return executable.substring(0, nameStart) + name.replace(DEFAULT_EXECUTABLE, PROBE);
    }

    /**
     * Returns the defaults: {@code ffmpeg} from the {@code PATH}, eight minutes to encode, three hours of audio, 128
     * MiB
     * a rendition, one thread.
     *
     * @return the default options.
     */
    public static FfmpegAudioOptions defaults() {

        return new FfmpegAudioOptions(DEFAULT_EXECUTABLE, DEFAULT_TIMEOUT, DEFAULT_PROBE_TIMEOUT, DEFAULT_MAX_DURATION,
            DEFAULT_MAX_OUTPUT_BYTES, DEFAULT_THREADS);
    }
}

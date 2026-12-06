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

package dev.daymor.ultimanexus.jvm.infrastructure.file.image.ffmpeg;

import java.time.Duration;
import java.util.Objects;

/**
 * Which ffmpeg renders images, how long one rendering may take, and how large an image it may decode.
 *
 * {@snippet :
 *
 * FfmpegOptions options = new FfmpegOptions("/usr/local/bin/ffmpeg", Duration.ofSeconds(30), 100_000_000L);
 * }
 *
 * @param  executable the ffmpeg to run: a path, or a name looked up on the {@code PATH}. ffmpeg 8 or later
 *                    reads every format people attach, HEIC and AVIF included.
 * @param  timeout    the longest one rendering may take; past it ffmpeg is killed and the upload refused.
 * @param  maxPixels  the most pixels one uploaded image may decode to; a larger one is refused before it
 *                    is decoded, so a small file declaring an enormous image cannot exhaust the host's
 *                    memory.
 * @author            Malcolm Rozé
 * @see               FfmpegImageRenditions
 * @since             0.9.0
 */
public record FfmpegOptions(String executable, Duration timeout, long maxPixels) {

    /** The ffmpeg run unless another is named: the one found on the {@code PATH}. */
    public static final String DEFAULT_EXECUTABLE = "ffmpeg";

    /**
     * The longest one rendering may take unless another bound is set: long enough for a large photograph on
     * a slow host, short enough that an image built to make a decoder spin cannot hold a worker for long.
     */
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);

    /**
     * The most pixels an image may decode to unless another bound is set: one hundred megapixels, above
     * what current phones and most cameras take.
     */
    public static final long DEFAULT_MAX_PIXELS = 100_000_000L;

    /** The name of ffmpeg's header reader, installed beside it. */
    private static final String PROBE = "ffprobe";

    /**
     * Canonical constructor refusing options ffmpeg could not run with.
     *
     * @param executable the ffmpeg to run.
     * @param timeout    the longest one rendering may take.
     * @param maxPixels  the most pixels one image may decode to.
     */
    public FfmpegOptions {

        Objects.requireNonNull(executable, "executable");
        Objects.requireNonNull(timeout, "timeout");

        if (executable.isBlank()) {

            throw new IllegalArgumentException("The ffmpeg executable is a path or a program name, not blank.");
        }

        if (timeout.isNegative() || timeout.isZero()) {

            throw new IllegalArgumentException("The image rendering timeout is positive: " + timeout);
        }

        if (maxPixels <= 0 || maxPixels > Integer.MAX_VALUE) {

            throw new IllegalArgumentException(
                "The pixel bound is from 1 to " + Integer.MAX_VALUE + ", the most ffmpeg accepts: " + maxPixels);
        }
    }

    /**
     * The ffprobe shipped beside the ffmpeg to run: the same name or path, with {@code ffmpeg} in its file name
     * read as {@code ffprobe} — every ffmpeg distribution installs the two together.
     *
     * {@snippet :
     *
     * String probe = new FfmpegOptions("/opt/ffmpeg/bin/ffmpeg", timeout, pixels).probeExecutable();
     * // "/opt/ffmpeg/bin/ffprobe"
     * }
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
     * Returns the defaults: {@code ffmpeg} from the {@code PATH}, thirty seconds, one hundred megapixels.
     *
     * {@snippet :
     *
     * ImageRenditionPort renditions = new FfmpegImageRenditions(FfmpegOptions.defaults());
     * }
     *
     * @return the default options.
     */
    public static FfmpegOptions defaults() {

        return new FfmpegOptions(DEFAULT_EXECUTABLE, DEFAULT_TIMEOUT, DEFAULT_MAX_PIXELS);
    }
}

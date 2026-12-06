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

import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the size a tiled image declares for its assembled picture, before anything is decoded.
 *
 * <p>
 * A HEIC or AVIF photograph from a recent phone is stored as a grid of tiles, each an image of its own that
 * ffmpeg decodes separately and then assembles. {@code -max_pixels} bounds each decoded frame — each tile —
 * so a file made of many small tiles declaring an enormous picture would pass it and still exhaust the
 * host's memory when assembled. ffprobe reads the grid's declared size from the container's headers alone,
 * fenced like the rendering itself, so an oversized picture is refused before a pixel is decoded.
 * </p>
 *
 * {@snippet :
 *
 * List<String> probe = FfmpegGridProbe.command(options, work.resolve("source"));
 *
 * long canvas = FfmpegGridProbe.largestCanvas(runner.run(probe, work).output()); // 0 for an untiled image
 * }
 *
 * @author Malcolm Rozé
 * @see    FfmpegImageRenditions
 * @since  0.9.0
 */
final class FfmpegGridProbe {

    /** A declared grid width, one line per tile grid. */
    private static final Pattern WIDTH = Pattern.compile("(?m)^coded_width=(\\d+)$");

    /** A declared grid height, one line per tile grid, in the same order as the widths. */
    private static final Pattern HEIGHT = Pattern.compile("(?m)^coded_height=(\\d+)$");

    private FfmpegGridProbe() {

        // Not instantiable
    }

    /**
     * The ffprobe invocation printing every tile grid's declared size, one {@code key=value} per line.
     *
     * @param  options which ffmpeg runs, which names the ffprobe beside it.
     * @param  source  the upload.
     * @return         the command, program first.
     */
    static List<String> command(final FfmpegOptions options, final Path source) {

        return List.of(options.probeExecutable(), "-v", "error", "-protocol_whitelist", "file", "-format_whitelist",
            FfmpegRenditionCommand.IMAGE_DEMUXERS, "-show_entries", "stream_group_component=coded_width,coded_height",
            "-of", "default=noprint_wrappers=1", source.toString());
    }

    /**
     * The pixels of the largest picture a tile grid of the upload declares.
     *
     * @param  output what ffprobe printed.
     * @return        the largest declared picture's pixel count, or {@code 0} when the upload holds no tile grid.
     */
    static long largestCanvas(final String output) {

        final Matcher widths = WIDTH.matcher(output);
        final Matcher heights = HEIGHT.matcher(output);
        long largest = 0L;

        while (widths.find() && heights.find()) {

            largest = Math.max(largest, Long.parseLong(widths.group(1)) * Long.parseLong(heights.group(1)));
        }

        return largest;
    }
}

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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;
import dev.daymor.ultimanexus.jvm.application.contract.file.AspectRatio;
import dev.daymor.ultimanexus.jvm.application.contract.file.ImageRenditionSpec;

/**
 * The ffmpeg invocation rendering every rendition of one upload in a single run.
 *
 * <p>
 * Its own class so that the options making the run safe are asserted by a test rather than trusted to a
 * reader. The upload is read once and each rendition is a separate output of the same run:
 * </p>
 * <ul>
 * <li>{@code -protocol_whitelist file} lets ffmpeg open local files only, and {@code -format_whitelist}
 * lets only image demuxers read the upload — a file that is really a playlist, the classic way to make
 * ffmpeg read a server's own files into its output, is refused before it is parsed. Both precede the input
 * they limit.</li>
 * <li>{@code -max_pixels} refuses an image larger than the configured bound before it is decoded.</li>
 * <li>{@code -map_metadata -1} drops every piece of metadata from each output: a phone photo records where
 * it was taken, and renditions are served to everyone who can read the record.</li>
 * <li>{@code -frames:v 1} takes the first frame of an animated image.</li>
 * <li>One {@code -filter_complex} graph splits the decoded image into one chain per size, each output mapped
 * to its own chain. The graph's input is left unlabelled, so ffmpeg binds it to the whole picture: the one
 * video stream of an ordinary image, and the assembled grid of a tiled HEIC or AVIF, whose tiles are separate
 * streams that a simple {@code -vf} filter cannot be combined with.</li>
 * <li>With an aspect, the largest centred region of that shape is cut first and then scaled to the exact
 * rendition size; without one, the image is scaled so its longer side has the size. Lanczos, because a
 * large reduction with a cheaper filter shimmers on fine detail.</li>
 * </ul>
 *
 * {@snippet :
 *
 * List<String> command = FfmpegRenditionCommand.of(FfmpegOptions.defaults(), spec, workDirectory);
 * }
 *
 * @author Malcolm Rozé
 * @see    FfmpegImageRenditions
 * @since  0.9.0
 */
final class FfmpegRenditionCommand {

    /** The name the upload is written under: without an extension, so ffmpeg decides the format from the bytes. */
    static final String SOURCE = "source";

    /**
     * The demuxers an upload may be read by: one per raster format, and nothing that can refer to other
     * files. {@code apng} reads a PNG that turns out to be animated; {@code mov} is how ffmpeg reads HEIC and
     * AVIF, and it never follows the external references a movie may carry unless told to.
     */
    static final String IMAGE_DEMUXERS = "png_pipe,apng,jpeg_pipe,webp_pipe,gif,gif_pipe,bmp_pipe,tiff_pipe,mov";

    /** The label of a copy of the decoded image, one per size. */
    private static final String SPLIT_LABEL = "s";

    /** The label of a finished rendition, one per size. */
    private static final String OUTPUT_LABEL = "r";

    /** The lowest JPEG quantiser scale, the best quality. */
    private static final int BEST_JPEG_SCALE = 2;

    /** The highest JPEG quantiser scale, the smallest file. */
    private static final int WORST_JPEG_SCALE = 31;

    /** The highest AV1 constant-rate factor, the smallest file; {@code 0} is the best quality. */
    private static final int WORST_AV1_RATE = 63;

    /** The highest quality a spec declares. */
    private static final int HIGHEST_QUALITY = 100;

    /** The span between the lowest and highest quality a spec declares. */
    private static final int QUALITY_SPAN = HIGHEST_QUALITY - 1;

    /** The option naming the video codec of an output. */
    private static final String CODEC = "-c:v";

    /** The option naming the muxer of an output. */
    private static final String MUXER = "-f";

    /** The muxer writing one still image. */
    private static final String STILL_IMAGE_MUXER = "image2";

    /** Resizes with the Lanczos kernel. */
    private static final String LANCZOS = ":flags=lanczos";

    private FfmpegRenditionCommand() {

        // Not instantiable
    }

    /**
     * Returns the invocation rendering every rendition of the upload in {@code work}.
     *
     * @param  options which ffmpeg runs, and how large an image it may decode.
     * @param  spec    the renditions to produce.
     * @param  work    the directory holding the upload as {@link #SOURCE}, where each rendition is written
     *                 under its variant name.
     * @return         the command, program first.
     */
    static List<String> of(final FfmpegOptions options, final ImageRenditionSpec spec, final Path work) {

        final List<String> command = new ArrayList<>(List.of(options.executable(), "-nostdin", "-hide_banner", "-v",
            "error", "-xerror", "-protocol_whitelist", "file", "-format_whitelist", IMAGE_DEMUXERS, "-max_pixels",
            String.valueOf(options.maxPixels()), "-i", work.resolve(SOURCE).toString()));

        command.addAll(List.of("-filter_complex", graph(spec)));

        for (int index = 0; index < spec.sizes().size(); index++) {

            final int size = spec.sizes().get(index);
            command.addAll(List.of("-map", "[" + OUTPUT_LABEL + index + "]", "-map_metadata", "-1", "-frames:v", "1"));
            command.addAll(encoder(spec.format(), spec.quality()));
            command.add(work.resolve(spec.variant(size)).toString());
        }

        return Collections.unmodifiableList(command);
    }

    /**
     * The filter graph splitting the decoded image into one labelled chain per size, in declaration order.
     *
     * @param  spec the renditions.
     * @return      the graph, its outputs labelled {@code r0}, {@code r1}, and so on.
     */
    static String graph(final ImageRenditionSpec spec) {

        final List<Integer> sizes = spec.sizes();
        final StringBuilder graph = new StringBuilder("split=").append(sizes.size());

        for (int index = 0; index < sizes.size(); index++) {

            graph.append('[').append(SPLIT_LABEL).append(index).append(']');
        }

        for (int index = 0; index < sizes.size(); index++) {

            graph.append(";[")
                .append(SPLIT_LABEL)
                .append(index)
                .append(']')
                .append(filter(spec, sizes.get(index)))
                .append('[')
                .append(OUTPUT_LABEL)
                .append(index)
                .append(']');
        }

        return graph.toString();
    }

    /**
     * The filter chain turning the decoded image into the rendition of one size.
     *
     * @param  spec the renditions.
     * @param  size the rendition's size.
     * @return      the filter chain.
     */
    static String filter(final ImageRenditionSpec spec, final int size) {

        final AspectRatio aspect = spec.aspect();

        if (aspect == null) {

            return "scale='if(gte(iw,ih)," + size + ",-1)':'if(gte(iw,ih),-1," + size + ")'" + LANCZOS;
        }

        return "crop=w='min(iw,ih*"
            + aspect.width()
            + '/'
            + aspect.height()
            + ")':h='min(ih,iw*"
            + aspect.height()
            + '/'
            + aspect.width()
            + ")',scale="
            + aspect.widthAt(size)
            + ':'
            + aspect.heightAt(size)
            + LANCZOS;
    }

    /**
     * The encoder options writing one rendition in the format at the quality.
     *
     * @param  format  the rendition format.
     * @param  quality the declared quality, from {@code 1} to {@code 100}.
     * @return         the codec, its quality setting and the muxer.
     */
    static List<String> encoder(final ImageFormat format, final int quality) {

        return switch (format) {

            case WEBP -> List.of(CODEC, "libwebp", "-quality", String.valueOf(quality), MUXER, "webp");
            case JPEG -> List.of(CODEC, "mjpeg", "-q:v", String.valueOf(jpegScale(quality)), MUXER, STILL_IMAGE_MUXER);
            case PNG -> List.of(CODEC, "png", MUXER, STILL_IMAGE_MUXER);
            case AVIF -> List.of(CODEC, "libaom-av1", "-still-picture", "1", "-crf", String.valueOf(av1Rate(quality)),
                MUXER, "avif");
        };
    }

    private static int jpegScale(final int quality) {

        return BEST_JPEG_SCALE
            + Math.round((float) (HIGHEST_QUALITY - quality) * (WORST_JPEG_SCALE - BEST_JPEG_SCALE) / QUALITY_SPAN);
    }

    private static int av1Rate(final int quality) {

        return Math.round((float) (HIGHEST_QUALITY - quality) * WORST_AV1_RATE / QUALITY_SPAN);
    }
}

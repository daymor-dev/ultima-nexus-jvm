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
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;
import dev.daymor.ultimanexus.jvm.application.contract.file.ImageRenditionSpec;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FfmpegRenditionCommand}: the exact arguments ffmpeg is run with.
 *
 * <p>
 * The options that make the run safe are asserted here rather than trusted to a reader of the command:
 * which files may be opened, which demuxers may read them, how large an image may decode, that metadata is
 * dropped — and where each sits relative to the input it limits.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FfmpegRenditionCommandTest {

    /** The working directory the command reads from and writes to. */
    private static final Path WORK = Path.of("work");

    /** The ffmpeg the options name. */
    private static final String FFMPEG = "tools/ffmpeg";

    /** The pixel bound the options set. */
    private static final long MAX_PIXELS = 40_000_000L;

    /** The options every command is built with. */
    private static final FfmpegOptions OPTIONS = new FfmpegOptions(FFMPEG, Duration.ofMinutes(1), MAX_PIXELS);

    /** The option limiting which protocols may open a file. */
    private static final String PROTOCOLS = "-protocol_whitelist";

    /** The option limiting which demuxers may read the input. */
    private static final String DEMUXERS = "-format_whitelist";

    /** The option bounding the pixels an image may decode to. */
    private static final String PIXEL_BOUND = "-max_pixels";

    /** The square aspect. */
    private static final String SQUARE = "1:1";

    /** The quality every spec declares. */
    private static final int QUALITY = 82;

    /** The small size. */
    private static final int SMALL = 144;

    /** The large size. */
    private static final int LARGE = 512;

    /** The option naming the input. */
    private static final String INPUT = "-i";

    /** The option naming an output's codec. */
    private static final String CODEC = "-c:v";

    /** The option naming an output's muxer. */
    private static final String MUXER = "-f";

    /** The option dropping an output's metadata. */
    private static final String MAP_METADATA = "-map_metadata";

    /** The option limiting an output to one frame. */
    private static final String FRAMES = "-frames:v";

    /** The option naming the filter graph every rendition is drawn from. */
    private static final String FILTER = "-filter_complex";

    /** The first size's chain. */
    private static final String FIRST_OUTPUT = "[r0]";

    /** The second size's chain. */
    private static final String SECOND_OUTPUT = "[r1]";

    /** The option mapping an output to its chain. */
    private static final String MAP = "-map";

    /** The WebP encoder. */
    private static final String LIBWEBP = "libwebp";

    /** The WebP encoder's quality option. */
    private static final String WEBP_QUALITY = "-quality";

    /** The WebP muxer. */
    private static final String WEBP = "webp";

    /** The muxer writing one still image. */
    private static final String STILL_IMAGE = "image2";

    /** The JPEG quality-scale option. */
    private static final String JPEG_SCALE = "-q:v";

    /** The AV1 constant-rate-factor option. */
    private static final String AV1_RATE = "-crf";

    /** The highest quality. */
    private static final int BEST = 100;

    @Test
    void shouldFenceTheInputThenWriteEveryRenditionInOrder() {

        // Arrange
        final ImageRenditionSpec spec = ImageRenditionSpec.of(SQUARE, ImageFormat.WEBP, QUALITY, SMALL, LARGE);

        // Act
        final List<String> command = FfmpegRenditionCommand.of(OPTIONS, spec, WORK);

        // Assert
        assertThat(command).containsExactly(FFMPEG, "-nostdin", "-hide_banner", "-v", "error", "-xerror", PROTOCOLS,
            "file", DEMUXERS, "png_pipe,apng,jpeg_pipe,webp_pipe,gif,gif_pipe,bmp_pipe,tiff_pipe,mov", PIXEL_BOUND,
            "40000000", INPUT, WORK.resolve("source").toString(), FILTER, FfmpegRenditionCommand.graph(spec), MAP,
            FIRST_OUTPUT, MAP_METADATA, "-1", FRAMES, "1", CODEC, LIBWEBP, WEBP_QUALITY, String.valueOf(QUALITY), MUXER,
            WEBP, WORK.resolve("144.webp").toString(), MAP, SECOND_OUTPUT, MAP_METADATA, "-1", FRAMES, "1", CODEC,
            LIBWEBP, WEBP_QUALITY, String.valueOf(QUALITY), MUXER, WEBP, WORK.resolve("512.webp").toString());
    }

    // The graph's input is unlabelled so ffmpeg binds it to the whole picture, the assembled grid of a tiled
    // photograph included; each size is a chain of its own off one decoded copy.
    @Test
    void shouldSplitTheDecodedImageIntoOneLabelledChainPerSize() {

        // Arrange
        final ImageRenditionSpec spec = ImageRenditionSpec.of(SQUARE, ImageFormat.WEBP, QUALITY, SMALL, LARGE);

        // Act
        final String graph = FfmpegRenditionCommand.graph(spec);

        // Assert
        assertThat(graph).isEqualTo("split=2[s0][s1];[s0]"
            + squareFilter(SMALL)
            + FIRST_OUTPUT
            + ";[s1]"
            + squareFilter(LARGE)
            + SECOND_OUTPUT);
    }

    @Test
    void shouldLimitTheInputBeforeItIsOpened() {

        // Arrange
        final ImageRenditionSpec spec = ImageRenditionSpec.of(SQUARE, ImageFormat.WEBP, QUALITY, SMALL);

        // Act
        final List<String> command = FfmpegRenditionCommand.of(OPTIONS, spec, WORK);

        // Assert
        assertThat(List.of(command.indexOf(PROTOCOLS), command.indexOf(DEMUXERS), command.indexOf(PIXEL_BOUND)))
            .allSatisfy(at -> assertThat(at).isLessThan(command.indexOf(INPUT)));
    }

    @Test
    void shouldCropToTheAspectThenScaleToTheExactSizeWhenLandscape() {

        // Arrange
        final ImageRenditionSpec spec = ImageRenditionSpec.of("16:9", ImageFormat.WEBP, QUALITY, LARGE);

        // Act
        final String filter = FfmpegRenditionCommand.filter(spec, LARGE);

        // Assert
        assertThat(filter).isEqualTo("crop=w='min(iw,ih*16/9)':h='min(ih,iw*9/16)',scale=512:288:flags=lanczos");
    }

    @Test
    void shouldScaleTheLongerSideWhenKeepingTheSourceShape() {

        // Arrange
        final ImageRenditionSpec spec = ImageRenditionSpec.of("", ImageFormat.WEBP, QUALITY, SMALL);

        // Act
        final String filter = FfmpegRenditionCommand.filter(spec, SMALL);

        // Assert
        assertThat(filter).isEqualTo("scale='if(gte(iw,ih),144,-1)':'if(gte(iw,ih),-1,144)':flags=lanczos");
    }

    @Test
    void shouldEncodeJpegWithTheQuantiserScaleMatchingTheQuality() {

        // Arrange / Act
        final List<String> encoder = FfmpegRenditionCommand.encoder(ImageFormat.JPEG, QUALITY);

        // Assert
        assertThat(encoder).containsExactly(CODEC, "mjpeg", JPEG_SCALE, "7", MUXER, STILL_IMAGE);
    }

    @Test
    void shouldEncodePngLosslesslyWhateverTheQuality() {

        // Arrange / Act
        final List<String> encoder = FfmpegRenditionCommand.encoder(ImageFormat.PNG, QUALITY);

        // Assert
        assertThat(encoder).containsExactly(CODEC, "png", MUXER, STILL_IMAGE);
    }

    @Test
    void shouldEncodeAvifAsStillPictureWithTheRateMatchingTheQuality() {

        // Arrange / Act
        final List<String> encoder = FfmpegRenditionCommand.encoder(ImageFormat.AVIF, QUALITY);

        // Assert
        assertThat(encoder).containsExactly(CODEC, "libaom-av1", "-still-picture", "1", AV1_RATE, "11", MUXER, "avif");
    }

    @Test
    void shouldEncodeTheBestQualityAtTheLowestScaleAndRate() {

        // Arrange / Act
        final List<String> jpeg = FfmpegRenditionCommand.encoder(ImageFormat.JPEG, BEST);
        final List<String> avif = FfmpegRenditionCommand.encoder(ImageFormat.AVIF, BEST);

        // Assert
        assertThat(List.of(valueAfter(jpeg, JPEG_SCALE), valueAfter(avif, AV1_RATE))).containsExactly("2", "0");
    }

    @Test
    void shouldNameEachOutputByItsVariant() {

        // Arrange
        final ImageRenditionSpec spec = ImageRenditionSpec.of(SQUARE, ImageFormat.JPEG, QUALITY, SMALL);

        // Act
        final List<String> command = FfmpegRenditionCommand.of(OPTIONS, spec, WORK);

        // Assert
        assertThat(command.getLast()).isEqualTo(WORK.resolve("144.jpg").toString());
    }

    private static String squareFilter(final int size) {

        return "crop=w='min(iw,ih*1/1)':h='min(ih,iw*1/1)',scale=" + size + ':' + size + ":flags=lanczos";
    }

    private static String valueAfter(final List<String> arguments, final String option) {

        return arguments.get(arguments.indexOf(option) + 1);
    }
}

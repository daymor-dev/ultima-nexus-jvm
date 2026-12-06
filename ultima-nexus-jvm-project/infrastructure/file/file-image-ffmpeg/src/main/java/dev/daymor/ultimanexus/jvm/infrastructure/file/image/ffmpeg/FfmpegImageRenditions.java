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

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.daymor.ultimanexus.jvm.application.contract.file.DerivedFile;
import dev.daymor.ultimanexus.jvm.application.contract.file.ImageRenditionPort;
import dev.daymor.ultimanexus.jvm.application.contract.file.ImageRenditionSpec;
import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedFileTypeException;
import dev.daymor.ultimanexus.jvm.infrastructure.process.ProcessFailure;
import dev.daymor.ultimanexus.jvm.infrastructure.process.ProcessResult;
import dev.daymor.ultimanexus.jvm.infrastructure.process.ProcessRunner;

/**
 * Renders image renditions by running ffmpeg as a separate process.
 *
 * <p>
 * <strong>Why ffmpeg.</strong> It decodes every format people attach — JPEG, PNG, WebP, GIF, BMP and TIFF,
 * and from ffmpeg 8.0 HEIC and AVIF, including the tiled photographs recent phones take — and encodes WebP,
 * JPEG, PNG and AVIF. It is often already on a media server's host, it installs as one static binary where
 * a package manager is missing, and it needs no native binding inside the JVM.
 * </p>
 *
 * <p>
 * <strong>Why a process.</strong> An image decoder is the part of a server most exposed to hostile input.
 * Run as its own process, a decoder that crashes or is tricked takes down one rendering, not the server,
 * and it is killed outright when it runs past {@link FfmpegOptions#timeout()}. Its inputs are fenced as
 * {@code FfmpegRenditionCommand} describes: local files and image demuxers only, and a bound on the pixels
 * one image may decode to. Every piece of metadata is dropped from the renditions.
 * </p>
 *
 * <p>
 * Each call writes the upload to a private working directory, reads the size a tiled image declares with
 * ffprobe (refusing one whose assembled picture is past the pixel bound), runs ffmpeg once to write every rendition
 * beside it, reads them back and removes the directory. Bytes ffmpeg cannot decode, an image past the pixel
 * bound, and a rendering that runs out of time are the upload's fault and answered
 * {@link UnsupportedFileTypeException}, which the upload turns into {@code 415}; ffmpeg's own reason is
 * kept as the cause. An ffmpeg that cannot be started is the deployment's fault and answered
 * {@link IllegalStateException}.
 * </p>
 *
 * {@snippet :
 *
 * ImageRenditionPort renditions = new FfmpegImageRenditions(FfmpegOptions.defaults());
 *
 * List<DerivedFile> covers = renditions.render(upload, ImageRenditionSpec.of("1:1", ImageFormat.WEBP, 82, 144));
 * }
 *
 * @author Malcolm Rozé
 * @see    FfmpegOptions
 * @since  0.9.0
 */
public final class FfmpegImageRenditions implements ImageRenditionPort {

    /** The raster types ffmpeg decodes, named when an upload is refused. */
    private static final List<String> DECODABLE_TYPES = List.of("image/jpeg", "image/png", "image/webp", "image/gif",
        "image/bmp", "image/tiff", "image/heic", "image/heif", "image/avif");

    /** How much of ffmpeg's diagnostics a refusal carries. */
    private static final int DIAGNOSTIC_TAIL = 400;

    /** The prefix of each rendering's private working directory. */
    private static final String WORK_PREFIX = "ultima-nexus-image-";

    /** Reports a working directory that could not be removed. */
    private static final Logger LOGGER = LoggerFactory.getLogger(FfmpegImageRenditions.class);

    /** Which ffmpeg runs, for how long, on how large an image. */
    private final FfmpegOptions options;

    /** What runs ffmpeg, under {@link FfmpegOptions#timeout()}. */
    private final ProcessRunner runner;

    /**
     * Creates the renderer.
     *
     * @param options which ffmpeg runs, for how long, on how large an image.
     */
    public FfmpegImageRenditions(final FfmpegOptions options) {

        this.options = options;
        this.runner = new ProcessRunner(options.timeout());
    }

    @Override
    public List<DerivedFile> render(final UploadedFile source, final ImageRenditionSpec spec) {

        final Path work = workDirectory();

        try {

            copy(source, work.resolve(FfmpegRenditionCommand.SOURCE));
            refuseOversizedGrid(source, work);
            final ProcessResult result = run(FfmpegRenditionCommand.of(options, spec, work), work, source);

            if (!result.succeeded()) {

                throw refused(source,
                    new ProcessFailure(ProcessFailure.Reason.REFUSED,
                        options.executable()
                            + " exited with status "
                            + result.exitStatus()
                            + ": "
                            + result.diagnosticsTail(DIAGNOSTIC_TAIL)));
            }

            return renditionsIn(work, spec);
        } finally {

            remove(work);
        }
    }

    // The pixel bound ffmpeg enforces applies to each decoded frame, which for a tiled photograph is each tile;
    // the picture the tiles assemble into is bounded here, from its declared size, before anything is decoded.
    private void refuseOversizedGrid(final UploadedFile source, final Path work) {

        final ProcessResult probed
            = run(FfmpegGridProbe.command(options, work.resolve(FfmpegRenditionCommand.SOURCE)), work, source);
        final long canvas = FfmpegGridProbe.largestCanvas(probed.output());

        if (canvas > options.maxPixels()) {

            throw refused(source,
                new ProcessFailure(ProcessFailure.Reason.REFUSED,
                    "The image's tiles assemble into "
                        + canvas
                        + " pixels, more than the "
                        + options.maxPixels()
                        + " an image may decode to."));
        }
    }

    private ProcessResult run(final List<String> command, final Path work, final UploadedFile source) {

        try {

            return runner.run(command, work);
        } catch (final ProcessFailure failure) {

            if (isTheImagesFault(failure)) {

                throw refused(source, failure);
            }
            throw hostFailure(failure);
        }
    }

    // A program that cannot be started is a deployment without it: the host's fault, not the upload's, so it
    // is not answered as an unsupported image. Only a rendering that ran out of time, or that was refused before
    // decoding, is the image's.
    private static boolean isTheImagesFault(final ProcessFailure failure) {

        return failure.reason() == ProcessFailure.Reason.TIMED_OUT || failure.reason() == ProcessFailure.Reason.REFUSED;
    }

    private IllegalStateException hostFailure(final ProcessFailure failure) {

        if (failure.reason() == ProcessFailure.Reason.NOT_STARTED) {

            return new IllegalStateException("Could not start "
                + options.executable()
                + " or the ffprobe beside it to render image renditions. Install ffmpeg 8 or later, or name the "
                + "one to run with ultima-nexus.file.image.ffmpeg.executable.", failure);
        }

        if (failure.reason() == ProcessFailure.Reason.INTERRUPTED) {

            return new IllegalStateException("Interrupted while rendering image renditions.", failure);
        }
        return new IllegalStateException(failure.getMessage(), failure);
    }

    private static UnsupportedFileTypeException refused(final UploadedFile source, final ProcessFailure reason) {

        return new UnsupportedFileTypeException(source.contentType(), DECODABLE_TYPES, reason);
    }

    private static void copy(final UploadedFile source, final Path target) {

        try (InputStream content = source.openStream()) {

            Files.copy(content, target);
        } catch (final IOException failure) {

            throw new UncheckedIOException("Failed to hand the upload " + source.filename() + " to ffmpeg", failure);
        }
    }

    private static List<DerivedFile> renditionsIn(final Path work, final ImageRenditionSpec spec) {

        final List<DerivedFile> rendered = new ArrayList<>(spec.sizes().size());

        for (final int size: spec.sizes()) {

            final String variant = spec.variant(size);

            try {

                rendered.add(
                    new DerivedFile(variant, spec.format().mediaType(), Files.readAllBytes(work.resolve(variant))));
            } catch (final IOException failure) {

                throw new UncheckedIOException("Failed to read the rendition " + variant, failure);
            }
        }

        return Collections.unmodifiableList(rendered);
    }

    private static Path workDirectory() {

        try {

            return Files.createTempDirectory(WORK_PREFIX);
        } catch (final IOException failure) {

            throw new UncheckedIOException("Failed to create a working directory for image renditions", failure);
        }
    }

    // Logged rather than thrown: the renditions are already read, and failing the upload because a scratch
    // file outlived it would lose the image over its temporary copy.
    private static void remove(final Path work) {

        try (Stream<Path> entries = Files.walk(work)) {

            for (final Path entry: entries.sorted(Comparator.reverseOrder()).toList()) {

                Files.deleteIfExists(entry);
            }
        } catch (final IOException failure) {

            if (LOGGER.isWarnEnabled()) {

                LOGGER.warn("Could not remove the image rendition working directory {}", work, failure);
            }
        }
    }
}

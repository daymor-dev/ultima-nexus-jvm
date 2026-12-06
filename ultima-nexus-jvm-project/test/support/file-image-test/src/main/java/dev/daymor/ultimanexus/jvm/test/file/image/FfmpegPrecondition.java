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

package dev.daymor.ultimanexus.jvm.test.file.image;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * Fails a test of image renditions, naming what it looked for, when the ffmpeg the application would run
 * cannot be started.
 *
 * <p>
 * The ffmpeg image renderer runs ffmpeg as a child process, so a test rendering images needs it on the
 * host. Without it every upload would fail with a server error, and the test would report that instead of
 * the missing tool. The executable is resolved as the application resolves it when nothing is configured
 * in its property files: {@code ULTIMA_NEXUS_FILE_IMAGE_FFMPEG_EXECUTABLE}, the environment spelling of
 * {@code ultima-nexus.file.image.ffmpeg.executable}, and otherwise {@code ffmpeg} on the {@code PATH}. The
 * test fails rather than being skipped: a renderer nobody ran is not a renderer anybody tested.
 * </p>
 *
 * {@snippet :
 *
 * @BeforeAll
 * static void requireFfmpeg() {
 *
 *     FfmpegPrecondition.requireFfmpeg();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FfmpegPrecondition {

    /** The environment variable naming the ffmpeg the application runs. */
    public static final String EXECUTABLE_VARIABLE = "ULTIMA_NEXUS_FILE_IMAGE_FFMPEG_EXECUTABLE";

    /** The ffmpeg run when the variable is not set. */
    private static final String ON_PATH = "ffmpeg";

    /** How long {@code ffmpeg -version} may take on a loaded machine. */
    private static final Duration VERSION_TIMEOUT = Duration.ofSeconds(30);

    private FfmpegPrecondition() {

        // Not instantiable
    }

    /**
     * Resolves the ffmpeg the application runs, and fails unless it starts and reports its version.
     *
     * @return                the executable: the variable's value, or {@code ffmpeg}.
     * @throws AssertionError when it cannot be started, does not finish, or exits unsuccessfully; the
     *                        message names the executable and how to provide it.
     */
    public static String requireFfmpeg() {

        final String executable = Objects.requireNonNullElse(System.getenv(EXECUTABLE_VARIABLE), ON_PATH);
        final int status = versionStatus(executable);

        if (status != 0) {

            throw new AssertionError(executable + " -version exited with status " + status + ". " + remedy());
        }

        return executable;
    }

    private static int versionStatus(final String executable) {

        final Process process;

        try {

            process = new ProcessBuilder(List.of(executable, "-hide_banner", "-version")).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .start();
            process.getOutputStream().close();
        } catch (final IOException missing) {

            throw new AssertionError(
                "Image renditions are rendered by ffmpeg, and " + executable + " could not be started. " + remedy(),
                missing);
        }

        return awaitStatus(process, executable);
    }

    private static int awaitStatus(final Process process, final String executable) {

        try {

            if (!process.waitFor(VERSION_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)) {

                process.destroyForcibly();

                throw new AssertionError(executable + " -version did not finish within " + VERSION_TIMEOUT + '.');
            }
        } catch (final InterruptedException interrupted) {

            process.destroyForcibly();
            Thread.currentThread().interrupt();

            throw new AssertionError("Interrupted while asking " + executable + " for its version.", interrupted);
        }

        return process.exitValue();
    }

    private static String remedy() {

        return "Install ffmpeg 8 or later on the PATH, or set " + EXECUTABLE_VARIABLE + " to where it is.";
    }
}

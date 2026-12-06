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

package dev.daymor.ultimanexus.jvm.infrastructure.process;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Runs an external program to completion under a hard timeout, and answers how it exited and what it
 * printed.
 *
 * <p>
 * <strong>Blocking</strong>, deliberately: waiting on a child process is a blocking wait whatever wraps it,
 * so a caller runs it on a worker thread, never on an event loop.
 * </p>
 *
 * <p>
 * The program is started with its arguments as a list, never through a shell, so no argument is ever
 * interpreted. Both output streams go to files in the caller's working directory rather than to pipes: a
 * pipe nobody drains fills its buffer — a few kilobytes — and then blocks the child forever, and ffmpeg is
 * chatty enough on a damaged file to fill one. Standard input is an empty file, so a program that reads it
 * sees its end at once. A run that outlives its timeout is killed, not abandoned: an orphaned decoder would
 * keep a core busy and hold the files the next attempt needs.
 * </p>
 *
 * {@snippet :
 *
 * ProcessResult result = new ProcessRunner(Duration.ofSeconds(30)).run(List.of("ffmpeg", "-version"), work);
 * }
 *
 * @author Malcolm Rozé
 * @see    ProcessResult
 * @see    ProcessFailure
 * @since  0.9.0
 */
public final class ProcessRunner implements CommandRunner {

    /**
     * How much of each output stream is kept: its last mebibyte. A damaged or hostile input can make a decoder
     * log without end for as long as the timeout lets it, and a stream read whole would turn that into the
     * server's memory; the end is kept because a program prints the reason it gave up last.
     */
    public static final int MAX_STREAM_BYTES = 1 << 20;

    /** How long to wait for a killed process to be reaped before giving up on it. */
    private static final Duration REAP_WAIT = Duration.ofSeconds(10);

    /** The suffix of the files the streams are collected in. */
    private static final String STREAM_SUFFIX = ".txt";

    /** The longest a single run may take. */
    private final Duration timeout;

    /**
     * Creates the runner.
     *
     * {@snippet :
     *
     * ProcessRunner runner = new ProcessRunner(Duration.ofSeconds(30));
     * }
     *
     * @param timeout the longest a single run may take before it is killed.
     */
    public ProcessRunner(final Duration timeout) {

        this.timeout = timeout;
    }

    /**
     * Runs a program to the end and answers how it exited and what it printed.
     *
     * {@snippet :
     *
     * ProcessResult result = runner.run(List.of("ffmpeg", "-i", "in.flac", "out.m4a"), workDirectory);
     *
     * boolean converted = result.succeeded();
     * }
     *
     * @param  command        the program and its arguments, one per element; never passed to a shell.
     * @param  workDirectory  where the output streams are collected; it must exist.
     * @return                the exit status and both output streams, whatever the exit status is.
     * @throws ProcessFailure when the program cannot be started, outlives the timeout, is interrupted, or
     *                        its output cannot be collected.
     */
    @Override
    public ProcessResult run(final List<String> command, final Path workDirectory) {

        final String program = command.getFirst();
        final Path input = createFile(workDirectory, "stdin");
        final Path output = createFile(workDirectory, "stdout");
        final Path errors = createFile(workDirectory, "stderr");
        final Process process = start(command, new Streams(input, output, errors), program);

        try {

            if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {

                kill(process);

                throw new ProcessFailure(ProcessFailure.Reason.TIMED_OUT,
                    program + " did not finish within " + timeout + " and was stopped.");
            }
        } catch (final InterruptedException interrupted) {

            kill(process);
            Thread.currentThread().interrupt();

            throw new ProcessFailure(ProcessFailure.Reason.INTERRUPTED,
                program + " was interrupted before it finished.", interrupted);
        }

        return new ProcessResult(process.exitValue(), read(output), read(errors));
    }

    private static Process start(final List<String> command, final Streams streams, final String program) {

        try {

            return new ProcessBuilder(command).redirectInput(streams.input().toFile())
                .redirectOutput(streams.output().toFile())
                .redirectError(streams.errors().toFile())
                .start();
        } catch (final IOException missing) {

            throw new ProcessFailure(ProcessFailure.Reason.NOT_STARTED,
                "Could not start "
                    + program
                    + ". Is it installed, and on the PATH when named without a path? "
                    + missing.getMessage(),
                missing);
        }
    }

    private static void kill(final Process process) {

        process.destroyForcibly();

        try {

            process.waitFor(REAP_WAIT.toMillis(), TimeUnit.MILLISECONDS);
        } catch (final InterruptedException interrupted) {

            Thread.currentThread().interrupt();
        }
    }

    private static Path createFile(final Path workDirectory, final String prefix) {

        try {

            return Files.createTempFile(workDirectory, prefix, STREAM_SUFFIX);
        } catch (final IOException failure) {

            throw new ProcessFailure(ProcessFailure.Reason.WORKING_FILES,
                "Could not create a working file in " + workDirectory, failure);
        }
    }

    // Only the last MAX_STREAM_BYTES are read. Decoded leniently: ffmpeg echoes file names and tags in whatever
    // encoding they were written in, and a
    // strict decoder would turn a readable diagnostic into an exception about the diagnostic.
    private static String read(final Path file) {

        try {

            try (SeekableByteChannel channel = Files.newByteChannel(file)) {

                final long kept = Math.min(channel.size(), MAX_STREAM_BYTES);
                channel.position(channel.size() - kept);
                final ByteBuffer buffer = ByteBuffer.allocate((int) kept);

                int read = 0;

                while (buffer.hasRemaining() && read >= 0) {

                    read = channel.read(buffer);
                }

                return new String(buffer.array(), 0, buffer.position(), StandardCharsets.UTF_8);
            }
        } catch (final IOException failure) {

            throw new ProcessFailure(ProcessFailure.Reason.WORKING_FILES, "Could not read " + file, failure);
        }
    }

    /**
     * The files a run's three standard streams are connected to.
     *
     * @param input  the empty file the program reads as its standard input.
     * @param output the file its standard output is collected in.
     * @param errors the file its standard error is collected in.
     */
    private record Streams(Path input, Path output, Path errors) {}
}

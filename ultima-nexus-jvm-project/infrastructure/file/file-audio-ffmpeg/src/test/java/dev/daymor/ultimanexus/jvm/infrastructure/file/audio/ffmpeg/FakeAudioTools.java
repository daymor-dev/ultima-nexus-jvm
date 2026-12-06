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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import dev.daymor.ultimanexus.jvm.infrastructure.process.CommandRunner;
import dev.daymor.ultimanexus.jvm.infrastructure.process.ProcessResult;

/**
 * A {@link CommandRunner} that starts nothing: it records every command and answers the way a script says.
 *
 * <p>
 * An ffmpeg command writes the {@code file:} outputs it names, so the renderer reads real files back; an ffprobe
 * command answers the report a function chooses from the command it was given.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FakeAudioTools implements CommandRunner {

    /** The name of the inspection program. */
    private static final String FFPROBE = "ffprobe";

    /** How many bytes an output gets unless told otherwise. */
    private static final int DEFAULT_OUTPUT_BYTES = 4;

    /** The prefix every path argument carries. */
    private static final String FILE = "file:";

    /** Every command run, in order. */
    private final List<List<String>> recorded = new ArrayList<>();

    /** The working directory of the first command. */
    private Path workDirectory;

    /** What ffprobe answers for a command. */
    private Function<List<String>, ProcessResult> prober = command -> new ProcessResult(0, "", "");

    /** What ffmpeg answers for a command, after it wrote the outputs. */
    private Function<List<String>, ProcessResult> encoder = command -> new ProcessResult(0, "", "");

    /** How many bytes each output gets. */
    private int outputBytes = DEFAULT_OUTPUT_BYTES;

    /**
     * Sets the answer of ffprobe.
     *
     * @param  answer the answer per command.
     * @return        this.
     */
    FakeAudioTools probing(final Function<List<String>, ProcessResult> answer) {

        this.prober = answer;
        return this;
    }

    /**
     * Sets the answer of ffmpeg.
     *
     * @param  answer the answer per command.
     * @return        this.
     */
    FakeAudioTools encoding(final Function<List<String>, ProcessResult> answer) {

        this.encoder = answer;
        return this;
    }

    /**
     * Sets how large each output file is written.
     *
     * @param  bytes the size.
     * @return       this.
     */
    FakeAudioTools writing(final int bytes) {

        this.outputBytes = bytes;
        return this;
    }

    @Override
    public ProcessResult run(final List<String> command, final Path directory) {

        recorded.add(List.copyOf(command));

        if (this.workDirectory == null) {

            this.workDirectory = directory;
        }

        if (command.getFirst().endsWith(FFPROBE)) {

            return prober.apply(command);
        }

        for (final String argument: command) {

            if (argument.startsWith(FILE) && argument.endsWith(".m4a")) {

                write(Path.of(argument.substring(FILE.length())));
            }
        }

        return encoder.apply(command);
    }

    /**
     * The commands run, in order.
     *
     * @return the commands.
     */
    List<List<String>> commands() {

        return recorded;
    }

    /**
     * The ffmpeg commands run.
     *
     * @return the commands whose program is not ffprobe.
     */
    List<List<String>> encodes() {

        return recorded.stream().filter(command -> !command.getFirst().endsWith(FFPROBE)).toList();
    }

    /**
     * The working directory the renderer used.
     *
     * @return the directory.
     */
    Path work() {

        return workDirectory;
    }

    private void write(final Path file) {

        try {

            Files.write(file, "x".repeat(outputBytes).getBytes(StandardCharsets.UTF_8));
        } catch (final IOException failure) {

            throw new IllegalStateException(failure);
        }
    }
}

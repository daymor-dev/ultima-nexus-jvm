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

package dev.daymor.ultimanexus.jvm.processor.common.kmp;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The sink a {@link KmpOutput} hands rendered multiplatform sources to.
 *
 * <p>
 * Multiplatform output goes to another module's source tree rather than
 * through the annotation-processing filer, so the write is an ordinary
 * file-system operation. Keeping it behind this interface lets a test
 * assert what a generator would emit without creating files, and leaves
 * room for a build that wants the sources routed somewhere else.
 * </p>
 *
 * <p>
 * Most output is rewritten on every build, so {@link #write} simply replaces
 * whatever was there. A file the user is meant to own goes through
 * {@link #writeIfAbsent} instead, which creates it once and never touches it
 * again.
 * </p>
 *
 * {@snippet :
 * KmpOutputWriter writer = KmpOutputWriter.toFileSystem();
 * KmpOutput output = KmpOutput.forOptions(options, writer);
 *
 * output.write("com.example.client", "CompanyClient.kt", source);
 * }
 *
 * @author Malcolm Rozé
 * @see    KmpOutput
 * @since  0.9.0
 */
public interface KmpOutputWriter {

    /**
     * The sink that creates the parent directories and writes the file.
     *
     * @return a writer over the real file system.
     */
    static KmpOutputWriter toFileSystem() {

        return new KmpOutputWriter() {

            @Override
            public void write(final Path target, final String source) {

                try {

                    final Path directory = target.getParent();

                    if (directory != null) {

                        Files.createDirectories(directory);
                    }
                    Files.writeString(target, source, StandardCharsets.UTF_8);
                } catch (final IOException e) {

                    throw new UncheckedIOException("Failed to write generated multiplatform source " + target, e);
                }
            }

            @Override
            public boolean writeIfAbsent(final Path target, final String source) {

                if (Files.exists(target)) {

                    return false;
                }
                write(target, source);
                return true;
            }
        };
    }

    /**
     * Writes one rendered source file.
     *
     * @param target the absolute path to write, including the file name.
     * @param source the rendered source text.
     */
    void write(Path target, String source);

    /**
     * Writes one rendered source file only when nothing occupies the path yet.
     *
     * <p>
     * This is the sink for a file the generator scaffolds and the user then
     * owns. Once the file exists, whatever it now contains is the user's, so a
     * later build must leave it exactly as it is.
     * </p>
     *
     * @param  target the absolute path to write, including the file name.
     * @param  source the rendered source text.
     * @return        {@code true} when the file was created, {@code false}
     *                when one was already there and was left untouched.
     */
    boolean writeIfAbsent(Path target, String source);
}

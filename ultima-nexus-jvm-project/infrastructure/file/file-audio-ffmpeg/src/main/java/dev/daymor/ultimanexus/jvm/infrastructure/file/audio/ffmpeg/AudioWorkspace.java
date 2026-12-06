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
import java.io.UncheckedIOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Comparator;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.daymor.ultimanexus.jvm.application.contract.file.DerivedFile;

/**
 * One conversion's private working directory: the upload is copied into it and the renditions are written in it.
 *
 * <p>
 * Created owner-only ({@code rwx------}) where the file system has POSIX permissions, in the creation call itself
 * rather than a later {@code chmod}, so another local user never sees an upload or its renditions (CWE-377). It is
 * removed when the conversion fails, or — because the renditions are files in it that the framework streams to the
 * store — when the last of them is released.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    <a href="https://cwe.mitre.org/data/definitions/377.html">CWE-377, Insecure Temporary File</a>
 * @since  0.9.0
 */
final class AudioWorkspace {

    /** The prefix of each conversion's private working directory. */
    private static final String WORK_PREFIX = "ultima-nexus-audio-";

    /** Reports a working directory that could not be removed. */
    private static final Logger LOGGER = LoggerFactory.getLogger(AudioWorkspace.class);

    /** The directory. */
    private final Path directory;

    private AudioWorkspace(final Path directory) {

        this.directory = directory;
    }

    /**
     * Creates a private working directory.
     *
     * @return                      the workspace.
     * @throws UncheckedIOException when the directory cannot be created.
     */
    static AudioWorkspace create() {

        try {

            return new AudioWorkspace(Files.createTempDirectory(WORK_PREFIX, ownerOnly()));
        } catch (final IOException failure) {

            throw new UncheckedIOException("Failed to create a working directory for audio renditions", failure);
        }
    }

    /**
     * The directory.
     *
     * @return the path.
     */
    Path path() {

        return directory;
    }

    /**
     * A release shared by {@code count} derived files: the directory is removed when the last one runs it.
     *
     * @param  count how many files live in the directory.
     * @return       the release every one of them is given.
     */
    DerivedFile.Release sharedBy(final int count) {

        final AtomicInteger remaining = new AtomicInteger(count);

        return () -> {

            if (remaining.decrementAndGet() == 0) {

                removeStrict();
            }
        };
    }

    /** Removes the directory, logging, never throwing, what could not be removed. */
    void remove() {

        try {

            removeStrict();
        } catch (final IOException failure) {

            if (LOGGER.isWarnEnabled()) {

                LOGGER.warn("Could not remove the audio rendition working directory {}", directory, failure);
            }
        }
    }

    private void removeStrict() throws IOException {

        try (Stream<Path> entries = Files.walk(directory)) {

            for (final Path entry: entries.sorted(Comparator.reverseOrder()).toList()) {

                Files.deleteIfExists(entry);
            }
        }
    }

    private static FileAttribute<?>[] ownerOnly() {

        if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {

            return new FileAttribute<?>[] {
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------"))
            };
        }

        return new FileAttribute<?>[0];
    }
}

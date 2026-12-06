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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the file-system {@link KmpOutputWriter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KmpOutputWriterTest {

    /** The rendered source fixture. */
    private static final String SOURCE = "package com.example\n";

    /** The generated file-name fixture. */
    private static final String FILE = "Company.kt";

    /** The package directory fixture. */
    private static final String EXAMPLE = "example";

    /** Stands in for a source file the user has edited by hand. */
    private static final String EDITED = "package com.example\n\n// hand-written\n";

    @Test
    void shouldCreateMissingParentDirectoriesWhenWriting(@TempDir final Path root) throws IOException {

        final Path target = root.resolve("com").resolve(EXAMPLE).resolve(FILE);

        KmpOutputWriter.toFileSystem().write(target, SOURCE);

        assertThat(Files.readString(target, StandardCharsets.UTF_8)).isEqualTo(SOURCE);
    }

    @Test
    void shouldReplaceTheContentWhenWritingOverAnExistingFile(@TempDir final Path root) throws IOException {

        final Path target = root.resolve(FILE);
        final KmpOutputWriter writer = KmpOutputWriter.toFileSystem();
        writer.write(target, EDITED);

        writer.write(target, SOURCE);

        assertThat(Files.readString(target, StandardCharsets.UTF_8)).isEqualTo(SOURCE);
    }

    @Test
    void shouldCreateTheFileWhenScaffoldingAnAbsentPath(@TempDir final Path root) throws IOException {

        final Path target = root.resolve("com").resolve(EXAMPLE).resolve(FILE);

        final boolean created = KmpOutputWriter.toFileSystem().writeIfAbsent(target, SOURCE);

        assertThat(created).isTrue();
        assertThat(Files.readString(target, StandardCharsets.UTF_8)).isEqualTo(SOURCE);
    }

    @Test
    void shouldPreserveHandWrittenContentWhenScaffoldingAnExistingPath(@TempDir final Path root) throws IOException {

        final Path target = root.resolve(FILE);
        Files.writeString(target, EDITED, StandardCharsets.UTF_8);

        final boolean created = KmpOutputWriter.toFileSystem().writeIfAbsent(target, SOURCE);

        assertThat(created).isFalse();
        assertThat(Files.readString(target, StandardCharsets.UTF_8)).isEqualTo(EDITED);
    }

    @Test
    void shouldPreserveAnEmptyFileWhenScaffoldingAnExistingPath(@TempDir final Path root) throws IOException {

        final Path target = root.resolve(FILE);
        Files.writeString(target, "", StandardCharsets.UTF_8);

        final boolean created = KmpOutputWriter.toFileSystem().writeIfAbsent(target, SOURCE);

        assertThat(created).isFalse();
        assertThat(Files.readString(target, StandardCharsets.UTF_8)).isEmpty();
    }
}

/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.starter.spring.file.local;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.test.functional.spring.cli.ApplicationProcess;
import dev.daymor.ultimanexus.jvm.test.functional.spring.cli.ApplicationRun;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves that an application built on {@code starter-spring-file-local} runs {@code files reconcile} when started
 * with it, and then ends instead of going on serving.
 *
 * <p>
 * The application is started in a JVM of its own on this module's classpath, so it holds exactly what the starter
 * brings. Without the command-line runtime the command would be registered but never run: the application would
 * print no report and stay up listening until it is stopped.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FilesReconcileCommandFT {

    /** How long the application may take to start, run the command and end. */
    private static final Duration BOUND = Duration.ofMinutes(2);

    /** The exit status of a reconcile run that found differences. */
    private static final int FINDINGS = 1;

    /** The root of the store the application is started with. */
    @TempDir
    private Path store;

    @Test
    void shouldRunTheCommandAndEndWhenStartedWithFilesReconcile() throws IOException, InterruptedException {

        // Arrange
        final Path stray = store.resolve(ReconcileApplication.BUCKET).resolve("stray.mp3");
        Files.createDirectories(stray.getParent());
        Files.writeString(stray, "no row refers to this file");
        Files.setLastModifiedTime(stray, FileTime.from(Instant.now().minus(Duration.ofDays(3))));

        // Act
        final ApplicationRun run = ApplicationProcess.of(ReconcileApplication.class)
            .withSetting("server.port", "0")
            .withSetting("ultima-nexus.file.base-path", store.toString())
            .run(BOUND, "files", "reconcile");

        // Assert
        assertThat(run.ended()).as("the application ends after the command instead of serving:%n%s", run.output())
            .isTrue();
        assertThat(run.status())
            .as("the command's own status, a stray file remains:%n%s%n%s", run.output(), run.errors())
            .isEqualTo(FINDINGS);
        assertThat(run.output()).contains("Buckets: " + ReconcileApplication.BUCKET)
            .contains("orphan reported " + ReconcileApplication.BUCKET + "/stray.mp3");
        assertThat(stray).as("a dry run deletes nothing").exists();
    }
}

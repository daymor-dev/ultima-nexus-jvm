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

package dev.daymor.ultimanexus.jvm.starter.spring.file.s3;

import java.io.IOException;
import java.time.Duration;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.cli.ApplicationProcess;
import dev.daymor.ultimanexus.jvm.test.functional.spring.cli.ApplicationRun;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves that an application built on {@code starter-spring-file-s3} runs {@code files reconcile} when started with
 * it, and then ends instead of going on serving.
 *
 * <p>
 * The application is started in a JVM of its own on this module's classpath, so it holds exactly what the starter
 * brings. Without the command-line runtime the command would be registered but never run: the application would
 * print no report and stay up listening until it is stopped. The S3 endpoint is never called, since the application
 * declares no attachment and so no bucket to look at.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FilesReconcileCommandFT {

    /** How long the application may take to start, run the command and end. */
    private static final Duration BOUND = Duration.ofMinutes(2);

    @Test
    void shouldRunTheCommandAndEndWhenStartedWithFilesReconcile() throws IOException, InterruptedException {

        // Arrange
        final ApplicationProcess application = ApplicationProcess.of(ReconcileApplication.class)
            .withSetting("server.port", "0")
            .withSetting("ultima-nexus.file.provider", "s3")
            .withSetting("ultima-nexus.file.s3.endpoint", "http://127.0.0.1:9")
            .withSetting("ultima-nexus.file.s3.access-key", "unused")
            .withSetting("ultima-nexus.file.s3.secret-key", "unused");

        // Act
        final ApplicationRun run = application.run(BOUND, "files", "reconcile");

        // Assert
        assertThat(run.ended()).as("the application ends after the command instead of serving:%n%s", run.output())
            .isTrue();
        assertThat(run.status())
            .as("the command's own status, nothing to reconcile:%n%s%n%s", run.output(), run.errors())
            .isZero();
        assertThat(run.output()).contains("Mode: dry run").contains("Summary: 0 referenced files");
    }
}

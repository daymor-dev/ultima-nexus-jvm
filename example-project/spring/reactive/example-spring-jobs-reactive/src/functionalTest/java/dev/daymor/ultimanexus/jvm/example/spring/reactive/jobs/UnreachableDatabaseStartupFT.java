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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.jobs;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Proves that a database which accepts a connection and never answers fails startup within the startup timeout.
 *
 * <p>
 * The database here is a local socket that completes the TCP handshake and then stays silent, which is what an
 * unreachable or hung database looks like to the driver. Before the startup wait was bounded, the reactive schema
 * initializer blocked on it for ever and the application neither started nor failed.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class UnreachableDatabaseStartupFT {

    /** The startup timeout the application is given. */
    private static final Duration TIMEOUT = Duration.ofSeconds(3);

    /** How long startup may take at most, far below a hang. */
    private static final Duration LIMIT = Duration.ofSeconds(60);

    /** The password the URL's credentials must never leak into a message. */
    private static final String PASSWORD = "never-shown-in-a-message";

    @Test
    void aSilentDatabaseFailsStartupWithinTheTimeoutAndSaysWhatToDo() throws IOException {

        try (ServerSocket silent = new ServerSocket(0, 1)) {

            final String hostAndPort = "localhost:" + silent.getLocalPort();
            final long started = System.nanoTime();

            assertThatThrownBy(() -> start(hostAndPort)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Startup gave up initialising")
                .hasMessageContaining(hostAndPort + "/database")
                .hasMessageContaining("ultima-nexus.startup.timeout")
                .hasMessageNotContaining(PASSWORD);
            assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(LIMIT);
        }
    }

    private static String url(final String hostAndPort) {

        return "r2dbc:postgresql://sa:" + PASSWORD + "@" + hostAndPort + "/database?sslmode=disable";
    }

    private static void start(final String hostAndPort) {

        // Command-line arguments, not default properties: the application's own properties file would override those.
        new SpringApplicationBuilder(JobsReactiveExampleApplication.class).web(WebApplicationType.REACTIVE)
            .run("--server.port=0", "--spring.docker.compose.enabled=false", "--spring.flyway.enabled=false",
                "--ultima-nexus.security.filter-chain.enabled=false", "--spring.r2dbc.url=" + url(hostAndPort),
                "--ultima-nexus.startup.timeout=" + TIMEOUT.toSeconds() + "s")
            .close();
    }
}

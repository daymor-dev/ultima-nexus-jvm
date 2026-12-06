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

package dev.daymor.ultimanexus.jvm.configuration.spring.migration;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FrameworkSchemaPostProcessor}: the switches the migration processor lists become defaults,
 * and nothing else does.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrameworkSchemaPostProcessorTest {

    /** The switch of the background-job module. */
    private static final String JOBS = "ultima-nexus.job.initialize-schema";

    /** The switch of the feature-flag store. */
    private static final String FLAGS = "ultima-nexus.feature-flags.store.initialize-schema";

    /** Ends a line of the resource that turns a switch off. */
    private static final String OFF = "=false\n";

    /** System under test. */
    private final FrameworkSchemaPostProcessor postProcessor = new FrameworkSchemaPostProcessor();

    private void process(final Path root, final MockEnvironment environment) throws IOException {

        // No parent, so only the resources under the root are visible.
        try (URLClassLoader loader = new URLClassLoader(new URL[] {
            root.toUri().toURL()
        }, null)) {

            final SpringApplication application = new SpringApplication();
            application.setResourceLoader(new DefaultResourceLoader(loader));
            postProcessor.postProcessEnvironment(environment, application);
        }
    }

    private static void list(final Path root, final String content) throws IOException {

        final Path file = root.resolve(FrameworkSchemaPostProcessor.RESOURCE);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    @Test
    void shouldDefaultEveryListedSwitchToFalse(@TempDir final Path root) throws IOException {

        list(root, "# Written by the migration processor\n" + JOBS + OFF + FLAGS + OFF);
        final MockEnvironment environment = new MockEnvironment();

        process(root, environment);

        assertThat(environment.getProperty(JOBS, Boolean.class)).isFalse();
        assertThat(environment.getProperty(FLAGS, Boolean.class)).isFalse();
    }

    @Test
    void shouldYieldToSwitchTheApplicationSets(@TempDir final Path root) throws IOException {

        list(root, JOBS + OFF);
        final MockEnvironment environment = new MockEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("application", Map.of(JOBS, "true")));

        process(root, environment);

        assertThat(environment.getProperty(JOBS, Boolean.class)).isTrue();
    }

    @Test
    void shouldRegisterAtLowestPrecedence(@TempDir final Path root) throws IOException {

        list(root, JOBS + OFF);
        final MockEnvironment environment = new MockEnvironment();
        final int initialSize = environment.getPropertySources().size();

        process(root, environment);

        assertThat(environment.getPropertySources()
            .precedenceOf(environment.getPropertySources().get(FrameworkSchemaPostProcessor.PROPERTY_SOURCE_NAME)))
            .isEqualTo(initialSize);
    }

    @Test
    void shouldIgnoreAnythingButAnInitializeSchemaSwitch(@TempDir final Path root) throws IOException {

        list(root, "spring.main.banner-mode=off\nultima-nexus.job.poll-interval=1s\n" + JOBS + OFF);
        final MockEnvironment environment = new MockEnvironment();

        process(root, environment);

        assertThat(environment.getProperty("spring.main.banner-mode")).isNull();
        assertThat(environment.getProperty("ultima-nexus.job.poll-interval")).isNull();
        assertThat(environment.getProperty(JOBS, Boolean.class)).isFalse();
    }

    @Test
    void shouldChangeNothingWithoutTheResource(@TempDir final Path root) throws IOException {

        final MockEnvironment environment = new MockEnvironment();
        final int initialSize = environment.getPropertySources().size();

        process(root, environment);

        assertThat(environment.getPropertySources()).hasSize(initialSize);
        assertThat(environment.getProperty(JOBS)).isNull();
    }

    @Test
    void shouldReadTheResourceTheProcessorWrites() {

        assertThat(FrameworkSchemaPostProcessor.RESOURCE).isEqualTo("META-INF/db/framework-tables.properties");
    }
}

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

package dev.daymor.ultimanexus.jvm.configuration.spring.config;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.DefaultResourceLoader;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link PropertyNamespaceValidator}: the startup check that
 * reports an {@code ultima-nexus.*} key no configuration metadata declares.
 *
 * <p>
 * Each test reads its known keys from a metadata file of its own, through a
 * class loader that sees nothing else, so what counts as known is exactly
 * what the test wrote. Strict mode is used to observe the report: it turns the
 * warning into the exception the test can assert on.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PropertyNamespaceValidatorTest {

    /** The one key the fixture metadata declares. */
    private static final String KNOWN = "ultima-nexus.file.base-path";

    /** A near miss of {@link #KNOWN}, as a hand-typed configuration would carry it. */
    private static final String TYPO = "ultima-nexus.file.base-pth";

    /** The property escalating the report to a startup failure. */
    private static final String STRICT = "ultima-nexus.config.strict-namespace";

    /** The value turning strict mode on. */
    private static final String ON = "true";

    /** A value for the base path, as a deployment would set it. */
    private static final String MEDIA_ROOT = "/srv/media";

    /** The validator under test. */
    private final PropertyNamespaceValidator validator = new PropertyNamespaceValidator();

    /** The directory the fixture metadata is written into, the isolated loader's only root. */
    @TempDir
    private Path classpath;

    @Test
    void shouldNameTheKeyItWasMeantToBeWhenStrict() throws IOException {

        final StandardEnvironment environment = environment(Map.of(TYPO, MEDIA_ROOT, STRICT, ON));

        assertThatThrownBy(() -> validator.postProcessEnvironment(environment, applicationSeeing()))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining(TYPO + " (did you mean " + KNOWN + "?)");
    }

    @Test
    void shouldJudgeSystemPropertyLikeAnyOtherSource() throws IOException {

        // A typo passed on a command line arrives as a system property, the one place a binder's
        // ignoreUnknownFields cannot look.
        final StandardEnvironment environment = environment(Map.of(STRICT, ON));
        environment.getPropertySources()
            .addFirst(new MapPropertySource(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME,
                Map.of(TYPO, MEDIA_ROOT)));

        assertThatThrownBy(() -> validator.postProcessEnvironment(environment, applicationSeeing()))
            .hasMessageContaining(TYPO);
    }

    @Test
    void shouldAcceptEveryDeclaredKey() throws IOException {

        final StandardEnvironment environment = environment(Map.of(KNOWN, MEDIA_ROOT, STRICT, ON));

        assertThatCode(() -> validator.postProcessEnvironment(environment, applicationSeeing()))
            .doesNotThrowAnyException();
    }

    @Test
    void shouldOnlyWarnWhenNotStrict() throws IOException {

        final StandardEnvironment environment = environment(Map.of(TYPO, MEDIA_ROOT));

        assertThatCode(() -> validator.postProcessEnvironment(environment, applicationSeeing()))
            .doesNotThrowAnyException();
    }

    @Test
    void shouldJudgeNothingWithoutMetadata() {

        // With no metadata there is no known-key set, and calling every key unknown would bury a real report.
        final StandardEnvironment environment = environment(Map.of(TYPO, MEDIA_ROOT, STRICT, ON));
        final SpringApplication application = new SpringApplication();
        application.setResourceLoader(new DefaultResourceLoader(isolatedLoader()));

        assertThatCode(() -> validator.postProcessEnvironment(environment, application)).doesNotThrowAnyException();
    }

    private static StandardEnvironment environment(final Map<String, Object> properties) {

        final StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("test", properties));
        return environment;
    }

    // Declares the base path and the strict switch, which is itself a namespaced key the framework's own
    // metadata declares.
    private SpringApplication applicationSeeing() throws IOException {

        final Path metaInf = Files.createDirectories(classpath.resolve("META-INF"));
        final Path metadata = metaInf.resolve("spring-configuration-metadata.json");
        Files.writeString(metadata, "{\"properties\":[{\"name\":\"" + KNOWN + "\"},{\"name\":\"" + STRICT + "\"}]}",
            StandardCharsets.UTF_8);
        final SpringApplication application = new SpringApplication();
        application.setResourceLoader(new DefaultResourceLoader(isolatedLoader()));
        return application;
    }

    // The bootstrap loader as parent: the test classpath carries the framework's own metadata, which
    // would otherwise decide what counts as known.
    private URLClassLoader isolatedLoader() {

        try {

            return new URLClassLoader(new URL[] {
                classpath.toUri().toURL()
            }, null);
        } catch (final IOException failure) {

            throw new IllegalStateException(failure);
        }
    }
}

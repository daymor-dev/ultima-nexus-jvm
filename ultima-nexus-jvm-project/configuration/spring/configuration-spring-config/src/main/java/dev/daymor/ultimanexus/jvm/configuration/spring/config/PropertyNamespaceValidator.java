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
import java.io.InputStream;
import java.net.URL;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.PropertySource;

/**
 * Reports an {@code ultima-nexus.*} property the framework does not recognise, naming the
 * key it was probably meant to be.
 *
 * <p>
 * An unbound property is discarded in silence, and the owning record's documented fallback
 * then applies — so a misspelled {@code ultima-nexus.file.base-path} writes an entire media
 * library into the system temp directory while uploads, downloads, ranges and every test
 * keep passing. The failure only appears when {@code /tmp} is cleared, at which point every
 * row still exists with the right filename and size and no bytes behind it. This check turns
 * that into one line at startup.
 * </p>
 *
 * <p>
 * It also catches the same defect arriving from the other direction. When the framework
 * renames one of its own properties, a {@code @ConditionalOnProperty} naming the old key is
 * a string the compiler cannot check: the configuration silently stops activating, and an
 * application that relied on it starts clean and then refuses every request that needed it.
 * </p>
 *
 * <p>
 * <strong>Why an {@link EnvironmentPostProcessor} and not {@code ignoreUnknownFields}.</strong>
 * That flag is applied per binder class with no knowledge of the others, and several
 * framework prefixes are bound twice at different depths, so switching it on rejects valid
 * configuration. It also cannot see system properties or environment variables — precisely
 * where a typo passed on a command line arrives — and several documented keys are consumed
 * outside any binder, through {@code @Scheduled} and {@code @Value}. This hook runs after
 * config loading and can enumerate every source, which is what makes the check possible at
 * all.
 * </p>
 *
 * <p>
 * <strong>It warns rather than fails</strong>, because the known-key set is only as complete
 * as the metadata on the classpath, and configuration shared across versions may legitimately
 * carry a key a newer release understands. Set
 * {@code ultima-nexus.config.strict-namespace=true} to make it fail instead, which is the
 * right setting for a deployment whose configuration is generated rather than hand-written.
 * </p>
 *
 * {@snippet lang=properties :
 * # Turns the warning into a startup failure.
 * ultima-nexus.config.strict-namespace = true
 * }
 *
 * @author Malcolm Rozé
 * @see    PropertyNamespaceReport
 * @since  0.9.0
 */
public class PropertyNamespaceValidator implements EnvironmentPostProcessor, Ordered {

    /** Where Spring Boot's annotation processor writes the declared keys. */
    private static final String METADATA_RESOURCE = "META-INF/spring-configuration-metadata.json";

    /** The property escalating the warning to a startup failure. */
    private static final String STRICT_PROPERTY = "ultima-nexus.config.strict-namespace";

    /** The metadata array naming each declared property. */
    private static final String PROPERTIES_ARRAY = "properties";

    /** The count at which the singular noun reads correctly. */
    private static final int SINGLE = 1;

    /** Room for the preamble plus a line per key, so the report is built without regrowing. */
    private static final int REPORT_CHARS_PER_KEY = 80;

    /** Room for the fixed preamble and the closing hint. */
    private static final int REPORT_PREAMBLE_CHARS = 256;

    /** The metadata arrays holding a declared key's name. */
    private static final List<String> KEY_ARRAYS = List.of(PROPERTIES_ARRAY, "hints");

    /** Where the report is written. */
    private static final Logger LOG = LoggerFactory.getLogger(PropertyNamespaceValidator.class);

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        final Set<String> known = knownKeys(application.getClassLoader());

        if (known.isEmpty()) {

            // No metadata on the classpath means no known-key set, and judging every key unknown would
            // bury the real report in noise.
            return;
        }
        final List<PropertyNamespaceReport.Unknown> unknown
            = PropertyNamespaceReport.of(configuredKeys(environment), known);

        if (unknown.isEmpty()) {

            return;
        }
        report(unknown, environment.getProperty(STRICT_PROPERTY, Boolean.class, Boolean.FALSE));
    }

    /**
     * Runs after the configuration has been loaded, so every source can be read.
     *
     * @return the lowest precedence.
     */
    @Override
    public int getOrder() {

        return LOWEST_PRECEDENCE;
    }

    private static String plural(final int count) {

        if (count == SINGLE) {

            return "property";
        }

        return PROPERTIES_ARRAY;
    }

    private static void report(final List<PropertyNamespaceReport.Unknown> unknown, final boolean strict) {

        final StringBuilder message = new StringBuilder(REPORT_PREAMBLE_CHARS + unknown.size() * REPORT_CHARS_PER_KEY)
            .append("Unrecognised ultima-nexus configuration ")
            .append(plural(unknown.size()))
            .append(". Each is being ignored, so the framework's own default applies instead:");

        for (final PropertyNamespaceReport.Unknown entry: unknown) {

            message.append("\n  - ").append(entry.describe());
        }

        if (strict) {

            throw new IllegalStateException(message.toString());
        }
        message.append("\nSet ").append(STRICT_PROPERTY).append("=true to fail startup on this instead.");
        LOG.warn("{}", message);
    }

    // Read from every enumerable source rather than from the binder, so a system property or an
    // environment variable is judged the same as a line in application.properties -- which is where a
    // typo on a command line arrives, and the one place ignoreUnknownFields cannot look.
    private static Set<String> configuredKeys(final ConfigurableEnvironment environment) {

        final Set<String> keys = new LinkedHashSet<>();

        for (final PropertySource<?> source: environment.getPropertySources()) {

            if (source instanceof final EnumerablePropertySource<?> enumerable) {

                for (final String name: enumerable.getPropertyNames()) {

                    if (PropertyNamespaceReport.inNamespace(name)) {

                        keys.add(name);
                    }
                }
            }
        }

        return keys;
    }

    private static Set<String> knownKeys(final ClassLoader classLoader) {

        ClassLoader loader = classLoader;

        if (loader == null) {

            // The application's own loader rather than this class's: in a layered deployment the
            // framework jar may sit above the application, and its own loader cannot see the
            // application's metadata.
            loader = Thread.currentThread().getContextClassLoader();
        }
        final Set<String> known = new TreeSet<>();

        try {

            final Enumeration<URL> resources = loader.getResources(METADATA_RESOURCE);

            while (resources.hasMoreElements()) {

                collectKeys(resources.nextElement(), known);
            }
        } catch (final IOException failure) {

            // A metadata file that cannot be read leaves the check without a known-key set. Warning here
            // and returning what was gathered is better than failing a startup over a diagnostic.
            LOG.debug("Could not read configuration metadata; skipping namespace validation", failure);
        }

        return known;
    }

    private static void collectKeys(final URL resource, final Set<String> known) {

        try (InputStream stream = resource.openStream()) {

            final JsonNode root = new ObjectMapper().readTree(stream);

            for (final String array: KEY_ARRAYS) {

                for (final JsonNode entry: root.path(array)) {

                    final String name = entry.path("name").asText("");

                    if (PropertyNamespaceReport.inNamespace(name)) {

                        known.add(name);
                    }
                }
            }
        } catch (final IOException failure) {

            LOG.debug("Could not parse {}; skipping its keys", resource, failure);
        }
    }
}

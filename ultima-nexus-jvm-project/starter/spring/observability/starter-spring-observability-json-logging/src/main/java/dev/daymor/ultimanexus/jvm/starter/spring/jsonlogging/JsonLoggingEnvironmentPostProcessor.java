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

package dev.daymor.ultimanexus.jvm.starter.spring.jsonlogging;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;

/**
 * Flips Spring Boot's console log encoder to a structured JSON format
 * when the JSON-logging starter is on the classpath, while leaving any
 * explicit user override in {@code application.yml},
 * {@code application.properties}, environment variables, JVM system
 * properties, or command-line arguments untouched.
 *
 * <p>
 * The format the starter requests is controlled by the
 * {@code ultima-nexus.logging.format.console} property and defaults to
 * {@code ecs} (Elastic Common Schema, the convergence target between
 * ECS and OpenTelemetry log Semantic Conventions). Setting that
 * property to {@code logstash} or {@code gelf} switches to Spring
 * Boot's other built-in encoders. The post-processor reads the
 * resolved value once at startup and writes
 * {@code logging.structured.format.console} (and, when the user has
 * not opted out via {@code ultima-nexus.logging.format.file=off},
 * {@code logging.structured.format.file}) into a low-precedence
 * property source so user-supplied overrides always win.
 * </p>
 *
 * <p>
 * The post-processor runs at {@link Ordered#LOWEST_PRECEDENCE} and
 * adds its defaults via
 * {@link MutablePropertySources#addLast(org.springframework.core.env.PropertySource)},
 * placing them below every standard Spring Boot property source so the
 * standard externalized-configuration ordering (command-line args,
 * system properties, environment variables, config data files,
 * default properties) overrides them when present.
 * </p>
 *
 * {@snippet :
 * # application.properties (defaults if the starter is on the classpath)
 * # ultima-nexus.logging.format.console = ecs (also: logstash, gelf)
 * # logging.structured.format.console = ecs   (resolved from above)
 * # logging.structured.format.file = ecs      (set the next property to "off" to suppress this default)
 * # ultima-nexus.logging.format.file = ecs    (set to "off" to leave logging.structured.format.file unset)
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class JsonLoggingEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    /**
     * Property reading the starter's preferred structured-logging
     * format ({@code ecs}, {@code logstash}, {@code gelf}). Resolved
     * once at startup.
     */
    public static final String CONSOLE_FORMAT_PROPERTY = "ultima-nexus.logging.format.console";

    /**
     * Companion property the user sets to {@code off} to suppress the
     * default {@code logging.structured.format.file} value the starter
     * would otherwise emit. Defaults to mirroring
     * {@link #CONSOLE_FORMAT_PROPERTY}.
     */
    public static final String FILE_FORMAT_PROPERTY = "ultima-nexus.logging.format.file";

    /** Default format requested when the user sets neither property. */
    public static final String DEFAULT_FORMAT = "ecs";

    /** Sentinel value disabling the file-format default. */
    public static final String OFF_SENTINEL = "off";

    /** Name of the property source the post-processor installs. */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusJsonLoggingDefaults";

    /** Spring Boot key for the console structured-logging encoder. */
    static final String CONSOLE_KEY = "logging.structured.format.console";

    /** Spring Boot key for the file structured-logging encoder. */
    static final String FILE_KEY = "logging.structured.format.file";

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        final String consoleFormat = environment.getProperty(CONSOLE_FORMAT_PROPERTY, DEFAULT_FORMAT);
        final String fileFormat = environment.getProperty(FILE_FORMAT_PROPERTY, consoleFormat);

        final Map<String, Object> defaults = new LinkedHashMap<>(2);
        defaults.put(CONSOLE_KEY, consoleFormat);

        if (!OFF_SENTINEL.equalsIgnoreCase(fileFormat)) {

            defaults.put(FILE_KEY, fileFormat);
        }

        environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, defaults));
    }

    @Override
    public int getOrder() {

        return LOWEST_PRECEDENCE;
    }
}

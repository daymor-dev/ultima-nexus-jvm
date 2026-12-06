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
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.PropertiesLoaderUtils;

/**
 * Turns off the start-up creation of the tables the generated migration chain already creates, so the migrations
 * stay the only source of those tables.
 *
 * <p>
 * The migration processor lists, in {@value #RESOURCE}, the {@code initialize-schema} switch of every framework
 * module whose table it put in the chain (the {@code ultimanexus.migration.frameworkTables} option). This
 * post-processor reads every such resource on the classpath and ships each listed switch as a <em>default</em>
 * {@code false}, at the lowest precedence, so a switch the application sets itself, in any ordinary source, still
 * wins. Without the resource, nothing changes and each module keeps its own default of creating its table when it
 * is missing.
 * </p>
 *
 * {@snippet :
 * // Registered via META-INF/spring.factories - no application code needed. A resource line such as
 * // ultima-nexus.job.initialize-schema=false
 * // becomes the default of that property; an application that wants the module to create the table anyway sets
 * // ultima-nexus.job.initialize-schema=true
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FrameworkSchemaPostProcessor implements EnvironmentPostProcessor, Ordered {

    /** The resource the migration processor writes, in each jar or directory that holds a generated chain. */
    public static final String RESOURCE = "META-INF/db/framework-tables.properties";

    /** Name under which the defaults {@link MapPropertySource} is registered. */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusFrameworkSchemaDefaults";

    /** The only keys the resource may set: a module's start-up schema switch. */
    private static final Pattern SWITCH = Pattern.compile("ultima-nexus(\\.[a-z0-9-]+)+\\.initialize-schema");

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        final Map<String, Object> defaults = new LinkedHashMap<>();

        try {

            for (final Resource resource: resolver(application).getResources("classpath*:" + RESOURCE)) {

                final Properties listed = PropertiesLoaderUtils.loadProperties(resource);

                for (final String key: listed.stringPropertyNames()) {

                    if (SWITCH.matcher(key).matches()) {

                        defaults.put(key, Boolean.FALSE);
                    }
                }
            }
        } catch (final IOException unreadable) {

            throw new UncheckedIOException("The framework tables listed in " + RESOURCE + " cannot be read",
                unreadable);
        }

        if (!defaults.isEmpty()) {

            environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, defaults));
        }
    }

    private static PathMatchingResourcePatternResolver resolver(final SpringApplication application) {

        final ResourceLoader loader = application.getResourceLoader();

        if (loader == null) {

            return new PathMatchingResourcePatternResolver();
        }
        return new PathMatchingResourcePatternResolver(loader);
    }

    @Override
    public int getOrder() {

        return LOWEST_PRECEDENCE;
    }
}

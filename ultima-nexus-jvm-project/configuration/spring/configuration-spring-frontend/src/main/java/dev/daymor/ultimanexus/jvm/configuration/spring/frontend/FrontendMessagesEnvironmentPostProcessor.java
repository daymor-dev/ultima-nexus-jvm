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

package dev.daymor.ultimanexus.jvm.configuration.spring.frontend;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Adds the framework's own translation bundle to the application's basenames.
 *
 * <p>
 * Spring Boot resolves messages from {@code spring.messages.basename}, which
 * defaults to {@code messages} alone — so the bundle this framework ships would
 * never be read, and every framework sentence would fall back to the wording
 * baked into its enum even in an application that had translated it.
 * </p>
 *
 * <p>
 * Appending rather than defaulting is the whole point: a plain default is ignored
 * the moment an application sets a basename of its own, which is the common case.
 * The application's entries are kept first so a key it defines wins over the
 * framework's — that is what lets a consumer reword a framework sentence without
 * touching the framework.
 * </p>
 *
 * {@snippet :
 * // Registered through META-INF/spring.factories; nothing to call.
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class FrontendMessagesEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    /** The name identifying this processor's contribution in the environment. */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusFrontendMessageDefaults";

    /** The property listing the bundles messages are resolved from. */
    static final String BASENAME_KEY = "spring.messages.basename";

    /** The bundle this framework ships its own sentences in. */
    static final String FRAMEWORK_BASENAME = "ultima-nexus-messages";

    /** The basename Spring Boot resolves from when an application sets none. */
    static final String SPRING_DEFAULT_BASENAME = "messages";

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        final Set<String> basenames = new LinkedHashSet<>();
        final String declared = environment.getProperty(BASENAME_KEY);

        if (declared == null) {

            // Only when the application actually ships that bundle. Naming a basename makes Spring
            // resolve it, and a basename with no file behind it logs "ResourceBundle not found" on
            // every single lookup — noise this processor would be the sole cause of, in an
            // application that never asked for messages at all.
            if (hasDefaultBundle()) {

                basenames.add(SPRING_DEFAULT_BASENAME);
            }
        } else {

            Arrays.stream(declared.split(","))
                .map(String::trim)
                .filter(name -> !name.isEmpty())
                .forEach(basenames::add);
        }

        if (!basenames.add(FRAMEWORK_BASENAME)) {

            return;
        }
        final Map<String, Object> contribution = new LinkedHashMap<>(1);
        contribution.put(BASENAME_KEY, String.join(",", basenames));
        // First, not last: this value has to beat the application's own declaration rather than
        // stand in for a missing one, because it is that declaration it has just extended.
        environment.getPropertySources().addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, contribution));
    }

    /**
     * Whether the application ships the bundle Spring's default basename names.
     *
     * <p>
     * Probed on the classpath rather than assumed: Spring Boot's own default is only
     * a default, and an application with no {@code messages.properties} has no
     * bundle for it to name. Overridable so the absent-bundle branch is reachable in
     * a test, whose own classpath necessarily carries the fixture that makes the
     * other branch reachable.
     * </p>
     *
     * @return {@code true} when the bundle is on the classpath.
     */
    boolean hasDefaultBundle() {

        // The context classloader, not this class's own: the bundle belongs to the application,
        // and a launcher that loads the framework from a different loader than the application's
        // resources — a Spring Boot fat jar among them — would otherwise look in the wrong place.
        final ClassLoader loader = Thread.currentThread().getContextClassLoader();

        return loader != null && loader.getResource(SPRING_DEFAULT_BASENAME + ".properties") != null;
    }

    @Override
    public int getOrder() {

        return LOWEST_PRECEDENCE;
    }
}

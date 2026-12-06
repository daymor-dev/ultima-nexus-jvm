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

package dev.daymor.ultimanexus.jvm.configuration.spring.discovery;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Translates the {@code ultima-nexus.discovery.*} keys of {@link DiscoveryInstancesProperties} into the Spring-native
 * Spring Cloud simple discovery client settings.
 *
 * <p>
 * The translated values go into a {@link MapPropertySource} added at the end of the environment, so a native key the
 * application sets in any ordinary source wins over the wrapped key.
 * </p>
 *
 * {@snippet :
 * // Registered via META-INF/spring.factories - no application code needed.
 * // ultima-nexus.discovery.instances.billing=http://localhost:9201
 * // -> spring.cloud.discovery.client.simple.instances.billing[0].uri=http://localhost:9201
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class DiscoveryInstancesPostProcessor implements EnvironmentPostProcessor, Ordered {

    /** Name under which the translated {@link MapPropertySource} is registered. */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusDiscoveryInstancesWrapper";

    /** The key prefix of the simple discovery client instances. */
    public static final String INSTANCES_PROPERTY_PREFIX = "spring.cloud.discovery.client.simple.instances.";

    /** How far ahead of the lowest precedence the wrapper runs, so the framework defaults run after it. */
    private static final int ORDER_BEFORE_DEFAULTS = 100;

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        final DiscoveryInstancesProperties properties = Binder.get(environment)
            .bind(DiscoveryInstancesProperties.PREFIX, DiscoveryInstancesProperties.class)
            .orElse(null);

        if (properties == null) {

            return;
        }

        final Map<String, Object> translated = new LinkedHashMap<>(3);

        if (properties.instances() != null) {

            properties.instances().forEach((service, uris) -> {

                for (int index = 0; index < uris.size(); index++) {

                    translated.put(INSTANCES_PROPERTY_PREFIX + service + "[" + index + "].uri", uris.get(index));
                }
            });
        }

        if (!translated.isEmpty()) {

            environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, translated));
        }
    }

    @Override
    public int getOrder() {

        return LOWEST_PRECEDENCE - ORDER_BEFORE_DEFAULTS;
    }
}

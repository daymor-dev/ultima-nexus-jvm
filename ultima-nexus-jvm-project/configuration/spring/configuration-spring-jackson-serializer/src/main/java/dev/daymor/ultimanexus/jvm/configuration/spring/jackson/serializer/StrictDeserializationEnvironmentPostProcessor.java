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

package dev.daymor.ultimanexus.jvm.configuration.spring.jackson.serializer;

import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;

/**
 * Makes request bodies reject unknown JSON properties by shipping a
 * <em>default</em> {@code spring.jackson.deserialization.fail-on-unknown-properties=true}.
 *
 * <p>
 * Jackson 3 disables that feature by default, so a client posting a
 * field the target type does not declare has it silently dropped
 * rather than rejected. Generated request DTOs deliberately omit
 * server-owned fields (the id, read-only members); silently ignoring
 * them would let a client believe a value was accepted when it was
 * discarded. This processor turns the feature on so such requests
 * fail with {@code 400 Bad Request}.
 * </p>
 *
 * <p>
 * The property is contributed through a property source inserted at
 * the <em>end</em> of the chain (lowest precedence), so any value the
 * application supplies — in {@code application.properties}, an
 * environment variable, a command-line argument, or a profile —
 * overrides it. An application that prefers Jackson's lenient default
 * sets {@code spring.jackson.deserialization.fail-on-unknown-properties=false}.
 * </p>
 *
 * <p>
 * A property source is used rather than a {@code JsonMapperBuilderCustomizer}
 * because Spring Boot applies {@code spring.jackson.*} properties to
 * the same {@code JsonMapper} the MVC message converters use, whereas
 * a stand-alone customizer bean is not guaranteed to reach the
 * converter-building path.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class StrictDeserializationEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    /** The Jackson property toggled to a strict default. */
    private static final String FAIL_ON_UNKNOWN_PROPERTY = "spring.jackson.deserialization.fail-on-unknown-properties";

    /** Name of the property source carrying the framework's default. */
    private static final String PROPERTY_SOURCE_NAME = "ultimaNexusJvmJacksonDefaults";

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        final MutablePropertySources sources = environment.getPropertySources();

        if (sources.contains(PROPERTY_SOURCE_NAME)) {

            return;
        }
        sources.addLast(
            new MapPropertySource(PROPERTY_SOURCE_NAME, Map.of(FAIL_ON_UNKNOWN_PROPERTY, Boolean.TRUE.toString())));
    }

    @Override
    public int getOrder() {

        return LOWEST_PRECEDENCE;
    }
}

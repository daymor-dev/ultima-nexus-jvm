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

package dev.daymor.ultimanexus.jvm.starter.spring.metrics;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Sets exemplar- and Prometheus-friendly defaults when the metrics
 * starter is on the classpath, while leaving any explicit user
 * override untouched.
 *
 * <p>
 * Exemplars link a metric sample to the trace that produced it, so a
 * latency spike on a Prometheus chart jumps straight to the offending
 * trace. Spring Boot's {@code PrometheusExemplarsAutoConfiguration}
 * wires the exemplar sampler automatically once a Prometheus registry
 * and Micrometer Tracing are both present — this starter contributes
 * the registry, the tracing starter contributes the tracer. The
 * post-processor only sets the supporting defaults: it exposes the
 * {@code prometheus} actuator endpoint and opts into including
 * exemplars on histogram samples. Exemplars are emitted only in the
 * OpenMetrics scrape format; a deployment selects it on the Prometheus
 * side.
 * </p>
 *
 * <p>
 * The post-processor runs at {@link Ordered#LOWEST_PRECEDENCE} and
 * adds its defaults below every standard Spring Boot property source,
 * so command-line args, system properties, environment variables, and
 * config files all override them when present.
 * </p>
 *
 * {@snippet :
 * # application.properties (defaults if the metrics starter is on the classpath)
 * # management.endpoints.web.exposure.include = health, info, prometheus
 * # management.tracing.exemplars.include = true
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class MetricsEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    /** Name of the property source the post-processor installs. */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusMetricsDefaults";

    /** Actuator key listing the web-exposed endpoints. */
    static final String EXPOSURE_KEY = "management.endpoints.web.exposure.include";

    /** Default exposed endpoints: health, info, and the Prometheus scrape. */
    static final String EXPOSURE_DEFAULT = "health, info, prometheus";

    /** Key opting into trace exemplars on metric samples. */
    static final String EXEMPLARS_KEY = "management.tracing.exemplars.include";

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        final Map<String, Object> defaults = new LinkedHashMap<>(2);
        defaults.put(EXPOSURE_KEY, EXPOSURE_DEFAULT);
        defaults.put(EXEMPLARS_KEY, Boolean.TRUE.toString());
        environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, defaults));
    }

    @Override
    public int getOrder() {

        return LOWEST_PRECEDENCE;
    }
}

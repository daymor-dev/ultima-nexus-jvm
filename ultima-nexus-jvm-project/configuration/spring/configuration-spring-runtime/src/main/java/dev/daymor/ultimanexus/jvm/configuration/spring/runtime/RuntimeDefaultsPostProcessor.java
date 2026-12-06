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

package dev.daymor.ultimanexus.jvm.configuration.spring.runtime;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Contributes the framework's opinionated Spring application-runtime
 * defaults so a generated application runs on virtual threads, and on
 * HTTP/2 wherever it terminates TLS, without setting either property by hand.
 *
 * <p>
 * Two whole-application runtime defaults are applied via a
 * {@link MapPropertySource} registered at
 * {@link Ordered#LOWEST_PRECEDENCE the lowest precedence}, so any value
 * the application supplies — in {@code application.properties},
 * {@code application.yml}, an environment variable, a command-line
 * argument, or a profile — overrides it. No conditional annotation is
 * needed; Spring Boot's property-resolution order handles the override
 * semantics.
 * </p>
 * <table>
 * <caption>Spring application-runtime defaults</caption>
 * <tr>
 * <th>Property</th>
 * <th>Default</th>
 * <th>Rationale</th>
 * </tr>
 * <tr>
 * <td>{@code spring.threads.virtual.enabled}</td>
 * <td>{@code true}</td>
 * <td>Runs request handling and the framework's managed executors on
 * virtual threads. On Java 21+ blocking code (JDBC, the blocking
 * service stack) scales like reactive code while staying imperative,
 * so this is the right default for the servlet stack the framework
 * generates. Set to {@code false} to return to the platform-thread
 * pool.</td>
 * </tr>
 * <tr>
 * <td>{@code server.http2.enabled}</td>
 * <td>{@code true}</td>
 * <td>Enables HTTP/2 when the server itself terminates TLS (an SSL bundle,
 * key store or certificate is configured), where clients negotiate
 * {@code h2} through ALPN. A cleartext server is left on HTTP/1.1: the only
 * way a client reaches HTTP/2 there without prior knowledge is the
 * {@code Upgrade: h2c} handshake, which RFC 9113 deprecates, and an upgraded
 * stream can stall a response larger than the initial flow-control window
 * (the JDK {@code HttpClient} upgrades every new cleartext connection). Set
 * the property explicitly to serve {@code h2c} to clients that speak it with
 * prior knowledge.</td>
 * </tr>
 * </table>
 *
 * <p>
 * <b>Why {@code spring.aot.enabled} is not defaulted here:</b> that
 * property is a JVM system property meant to be passed at launch
 * ({@code -Dspring.aot.enabled=true}) and is only meaningful for a jar
 * that was AOT-processed at build time. Defaulting it as an application
 * property would either be ignored or, on a non-AOT-processed jar,
 * select AOT-generated bean definitions that do not exist. It is
 * therefore left to the build/launch configuration, not shipped as a
 * runtime default.
 * </p>
 *
 * {@snippet :
 * // Registered via META-INF/spring.factories
 * // — no application code needed. Users override by setting the
 * // property: spring.threads.virtual.enabled=false
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RuntimeDefaultsPostProcessor implements EnvironmentPostProcessor, Ordered {

    /**
     * Name under which the defaults {@link MapPropertySource} is
     * registered in the environment. Used by tests to assert the
     * source is present.
     */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusRuntimeDefaults";

    /** The Spring Boot virtual-threads property. */
    public static final String VIRTUAL_THREADS_PROPERTY = "spring.threads.virtual.enabled";

    /** The Spring Boot embedded-server HTTP/2 property. */
    public static final String HTTP2_PROPERTY = "server.http2.enabled";

    /** The properties any one of which makes the embedded server terminate TLS itself. */
    private static final List<String> TLS_MATERIAL_PROPERTIES
        = List.of("server.ssl.bundle", "server.ssl.key-store", "server.ssl.certificate");

    /** The switch that turns configured TLS material off. */
    private static final String SSL_ENABLED_PROPERTY = "server.ssl.enabled";

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        final Map<String, Object> defaults = new LinkedHashMap<>();
        defaults.put(VIRTUAL_THREADS_PROPERTY, Boolean.TRUE);

        if (terminatesTls(environment)) {

            defaults.put(HTTP2_PROPERTY, Boolean.TRUE);
        }
        environment.getPropertySources()
            .addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, Collections.unmodifiableMap(defaults)));
    }

    private static boolean terminatesTls(final ConfigurableEnvironment environment) {

        return environment.getProperty(SSL_ENABLED_PROPERTY, Boolean.class, Boolean.TRUE)
            && TLS_MATERIAL_PROPERTIES.stream().anyMatch(environment::containsProperty);
    }

    @Override
    public int getOrder() {

        // Run last so any EnvironmentPostProcessor that adds a
        // higher-precedence source (e.g. profile-specific overrides)
        // still takes precedence over these defaults.
        return LOWEST_PRECEDENCE;
    }
}

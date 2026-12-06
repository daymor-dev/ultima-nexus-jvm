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

package dev.daymor.ultimanexus.jvm.test.performance.spring;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.ConfigurableEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

/**
 * Unit tests for {@link AbstractSpringEndpointBenchmark}'s stack-neutral
 * boot helpers.
 *
 * <p>
 * These cover the two places a benchmark would otherwise silently target
 * the wrong stack: the context-path key, which differs between a servlet
 * container and WebFlux, and the reactive connection URL, which
 * Testcontainers does not derive from its JDBC one.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class SpringEndpointBenchmarkBootTest {

    /** The servlet context-path property key. */
    private static final String SERVLET_KEY = "server.servlet.context-path";

    /** The reactive base-path property key. */
    private static final String REACTIVE_KEY = "spring.webflux.base-path";

    /** The database host used across the URL tests. */
    private static final String HOST = "localhost";

    /** The mapped database port used across the URL tests. */
    private static final int PORT = 54_321;

    /** The database name used across the URL tests. */
    private static final String DATABASE = "bench";

    /** The servlet context path a blocking application declares. */
    private static final String SERVLET_PATH = "/api";

    /** The base path a WebFlux application declares. */
    private static final String REACTIVE_PATH = "/reactive";

    /** The application context the context path is read from. */
    @Mock
    private ConfigurableApplicationContext context;

    /** The environment holding the resolved properties. */
    @Mock
    private ConfigurableEnvironment environment;

    @Test
    void shouldReadServletContextPathWhenRunningOnServletStack() {

        given(context.getEnvironment()).willReturn(environment);
        given(environment.getProperty(SERVLET_KEY, "")).willReturn(SERVLET_PATH);

        final String contextPath = AbstractSpringEndpointBenchmark.contextPathOf(context);

        assertThat(contextPath).isEqualTo(SERVLET_PATH);
    }

    @Test
    void shouldFallBackToWebfluxBasePathWhenServletKeyIsAbsent() {

        given(context.getEnvironment()).willReturn(environment);
        given(environment.getProperty(SERVLET_KEY, "")).willReturn("");
        given(environment.getProperty(REACTIVE_KEY, "")).willReturn(REACTIVE_PATH);

        final String contextPath = AbstractSpringEndpointBenchmark.contextPathOf(context);

        assertThat(contextPath).as("a WebFlux app sets only the reactive key").isEqualTo(REACTIVE_PATH);
    }

    @Test
    void shouldReturnEmptyContextPathWhenNeitherStackSetsOne() {

        given(context.getEnvironment()).willReturn(environment);
        given(environment.getProperty(SERVLET_KEY, "")).willReturn("");
        given(environment.getProperty(REACTIVE_KEY, "")).willReturn("");

        final String contextPath = AbstractSpringEndpointBenchmark.contextPathOf(context);

        assertThat(contextPath).isEmpty();
    }

    @Test
    void shouldBuildR2dbcUrlFromContainerCoordinatesWhenBooting() {

        final String url = AbstractSpringEndpointBenchmark.r2dbcUrl(HOST, PORT, DATABASE);

        assertThat(url).isEqualTo("r2dbc:postgresql://localhost:54321/bench");
    }

    @Test
    void shouldNotProduceJdbcSchemeWhenBuildingReactiveUrl() {

        final String url = AbstractSpringEndpointBenchmark.r2dbcUrl(HOST, PORT, DATABASE);

        assertThat(url).as("the reactive driver rejects a jdbc: URL").doesNotStartWith("jdbc:").startsWith("r2dbc:");
    }
}

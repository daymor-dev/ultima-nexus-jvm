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

package dev.daymor.ultimanexus.jvm.configuration.spring.web.flux.path;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.reactive.accept.ApiVersionStrategy;
import org.springframework.web.reactive.config.ApiVersionConfigurer;

import dev.daymor.ultimanexus.jvm.configuration.spring.web.path.ApiVersioningProperties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ApiVersioningWebFluxConfigurer}: each wrapped key reaches WebFlux's
 * native version strategy.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApiVersioningWebFluxConfigurerTest {

    /** The header name used by the header strategy. */
    private static final String VERSION_HEADER = "X-API-Version";

    /** A request path. */
    private static final String NOTES = "/notes";

    /** The vendor media type of the example application. */
    private static final String VENDOR_TYPE = "application/vnd.application+json";

    @Test
    void shouldRegisterNoStrategyWhenNothingIsConfigured() {

        assertThat(configure(properties(null, null, null, List.of(), null)).strategy()).isNull();
    }

    @Test
    void shouldResolveVersionFromMediaTypeParameterWithoutBracketKey() {

        final ProbeConfigurer probe = configure(properties(null, null, VENDOR_TYPE, List.of("2"), "2"));
        final MockServerWebExchange exchange = MockServerWebExchange
            .from(MockServerHttpRequest.get(NOTES).header(HttpHeaders.ACCEPT, VENDOR_TYPE + ";version=2"));

        assertThat(probe.strategy().resolveApiVersion(exchange).block()).isEqualTo("2");
    }

    @Test
    void shouldResolveVersionFromHeader() {

        final ProbeConfigurer probe = configure(properties(VERSION_HEADER, null, null, List.of(), null));
        final MockServerWebExchange exchange
            = MockServerWebExchange.from(MockServerHttpRequest.get(NOTES).header(VERSION_HEADER, "4"));

        assertThat(probe.strategy().resolveApiVersion(exchange).block()).isEqualTo("4");
    }

    @Test
    void shouldResolveVersionFromQueryParameter() {

        final ProbeConfigurer probe = configure(properties(null, "v", null, List.of(), null));
        final MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(NOTES + "?v=5"));

        assertThat(probe.strategy().resolveApiVersion(exchange).block()).isEqualTo("5");
    }

    @Test
    void shouldApplyDefaultVersionAndRunAheadOfNativeConfigurer() {

        final ApiVersioningWebFluxConfigurer wrapped
            = new ApiVersioningWebFluxConfigurer(properties(VERSION_HEADER, null, null, List.of("1", "2"), "2"));
        final ProbeConfigurer probe = new ProbeConfigurer();

        wrapped.configureApiVersioning(probe);

        assertThat(probe.strategy().getDefaultVersion()).isEqualTo(probe.strategy().parseVersion("2"));
        assertThat(wrapped.getOrder()).isLessThan(Ordered.LOWEST_PRECEDENCE);
    }

    private static ApiVersioningProperties properties(
        final String header, final String queryParameter, final String mediaType, final List<String> supported,
        final String defaultVersion) {

        return new ApiVersioningProperties(
            new ApiVersioningProperties.Use(header, queryParameter, null, mediaType, "version"), supported,
            defaultVersion, null, null);
    }

    private static ProbeConfigurer configure(final ApiVersioningProperties properties) {

        final ProbeConfigurer probe = new ProbeConfigurer();

        new ApiVersioningWebFluxConfigurer(properties).configureApiVersioning(probe);
        return probe;
    }

    /** Exposes the strategy the configurer built. */
    private static final class ProbeConfigurer extends ApiVersionConfigurer {

        ApiVersionStrategy strategy() {

            return getApiVersionStrategy();
        }
    }
}

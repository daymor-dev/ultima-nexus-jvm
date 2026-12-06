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

package dev.daymor.ultimanexus.jvm.configuration.spring.web.mvc.path;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.accept.ApiVersionStrategy;
import org.springframework.web.accept.InvalidApiVersionException;
import org.springframework.web.servlet.config.annotation.ApiVersionConfigurer;

import dev.daymor.ultimanexus.jvm.configuration.spring.web.path.ApiVersioningProperties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ApiVersioningWebMvcConfigurer}: each wrapped key reaches Spring MVC's
 * native version strategy.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApiVersioningWebMvcConfigurerTest {

    /** The header name used by the header strategy. */
    private static final String VERSION_HEADER = "X-API-Version";

    /** The vendor media type of the example application. */
    private static final String VENDOR_TYPE = "application/vnd.application+json";

    @Test
    void shouldRegisterNoStrategyWhenNothingIsConfigured() {

        final ProbeConfigurer probe = configure(properties(null, null, null, null, List.of(), null));

        assertThat(probe.strategy()).isNull();
    }

    @Test
    void shouldResolveVersionFromMediaTypeParameterWithoutBracketKey() {

        final ProbeConfigurer probe = configure(properties(null, null, null, VENDOR_TYPE, List.of("2"), "2"));
        final MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.ACCEPT, VENDOR_TYPE + ";version=2");

        assertThat(probe.strategy().resolveVersion(request)).isEqualTo("2");
    }

    @Test
    void shouldResolveVersionFromConfiguredMediaTypeParameterName() {

        final ApiVersioningProperties properties = new ApiVersioningProperties(
            new ApiVersioningProperties.Use(null, null, null, VENDOR_TYPE, "rev"), List.of(), null, null, null);
        final MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.ACCEPT, VENDOR_TYPE + ";rev=3");

        assertThat(configure(properties).strategy().resolveVersion(request)).isEqualTo("3");
    }

    @Test
    void shouldResolveVersionFromHeader() {

        final ProbeConfigurer probe = configure(properties(VERSION_HEADER, null, null, null, List.of(), null));
        final MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(VERSION_HEADER, "4");

        assertThat(probe.strategy().resolveVersion(request)).isEqualTo("4");
    }

    @Test
    void shouldResolveVersionFromQueryParameter() {

        final ProbeConfigurer probe = configure(properties(null, "v", null, null, List.of(), null));
        final MockHttpServletRequest request = new MockHttpServletRequest();
        request.setQueryString("v=5");

        assertThat(probe.strategy().resolveVersion(request)).isEqualTo("5");
    }

    @Test
    void shouldApplyDefaultVersionAndRejectUnsupportedVersion() {

        final ProbeConfigurer probe = configure(properties(VERSION_HEADER, null, null, null, List.of("1", "2"), "2"));
        final ApiVersionStrategy strategy = probe.strategy();

        assertThat(strategy.getDefaultVersion()).isEqualTo(strategy.parseVersion("2"));
        assertThatThrownBy(() -> strategy.validateVersion(strategy.parseVersion("9"), new MockHttpServletRequest()))
            .isInstanceOf(InvalidApiVersionException.class);
    }

    @Test
    void shouldLetNativeKeysOverrideDefaultVersionBecauseTheyRunAfterTheWrappedKeys() {

        final ApiVersioningWebMvcConfigurer wrapped
            = new ApiVersioningWebMvcConfigurer(properties(VERSION_HEADER, null, null, null, List.of("1", "2"), "2"));
        final ProbeConfigurer probe = new ProbeConfigurer();

        wrapped.configureApiVersioning(probe);
        probe.setDefaultVersion("1");

        assertThat(wrapped.getOrder()).isLessThan(Ordered.LOWEST_PRECEDENCE);
        assertThat(probe.strategy().getDefaultVersion()).isEqualTo(probe.strategy().parseVersion("1"));
    }

    private static ApiVersioningProperties properties(
        final String header, final String queryParameter, final Integer pathSegment, final String mediaType,
        final List<String> supported, final String defaultVersion) {

        return new ApiVersioningProperties(
            new ApiVersioningProperties.Use(header, queryParameter, pathSegment, mediaType, "version"), supported,
            defaultVersion, null, null);
    }

    private static ProbeConfigurer configure(final ApiVersioningProperties properties) {

        final ProbeConfigurer probe = new ProbeConfigurer();

        new ApiVersioningWebMvcConfigurer(properties).configureApiVersioning(probe);
        return probe;
    }

    /** Exposes the strategy the configurer built. */
    private static final class ProbeConfigurer extends ApiVersionConfigurer {

        ApiVersionStrategy strategy() {

            return getApiVersionStrategy();
        }
    }
}

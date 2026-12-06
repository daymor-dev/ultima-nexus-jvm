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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.hateoas;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HateoasLinkContextResolverTest {

    /** Hostname used by the mocked requests; matches {@link MockHttpServletRequest}'s default. */
    private static final String LOCALHOST = "localhost";

    /** Custom server name used to assert the resolver echoes the request's host. */
    private static final String EXAMPLE_HOST = "api.example.test";

    /** Non-default HTTP port used to assert the resolver renders ports explicitly. */
    private static final int CUSTOM_PORT = 8443;

    /** Servlet container context path used to assert the resolver carries it through. */
    private static final String CONTEXT_PATH = "/ctx";

    /** URL scheme prefix the assertions concatenate with the host portion. */
    private static final String HTTP_SCHEME = "http://";

    /** The API prefix the REST routes are mounted under, appended to every link. */
    private static final String API_PREFIX = "/api";

    /** Resolver under test, freshly constructed before each case with no API prefix. */
    private HateoasLinkContextResolver resolver;

    @BeforeEach
    void setUp() {

        resolver = new HateoasLinkContextResolver("");
    }

    @AfterEach
    void tearDown() {

        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void shouldReturnSchemeHostPrefixWhenRequestUsesDefaultPortAndEmptyContextPath() {

        bindRequest(new MockHttpServletRequest());

        final String prefix = resolver.currentRequestUrlPrefix();

        assertThat(prefix).isEqualTo(HTTP_SCHEME + LOCALHOST);
    }

    @Test
    void shouldIncludeNonDefaultPortInPrefixWhenRequestUsesCustomPort() {

        final MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServerName(EXAMPLE_HOST);
        request.setServerPort(CUSTOM_PORT);
        bindRequest(request);

        final String prefix = resolver.currentRequestUrlPrefix();

        assertThat(prefix).isEqualTo(HTTP_SCHEME + EXAMPLE_HOST + ":" + CUSTOM_PORT);
    }

    @Test
    void shouldAppendContextPathToPrefixWhenServletContainerExposesOne() {

        final MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContextPath(CONTEXT_PATH);
        bindRequest(request);

        final String prefix = resolver.currentRequestUrlPrefix();

        assertThat(prefix).isEqualTo(HTTP_SCHEME + LOCALHOST + CONTEXT_PATH);
    }

    @Test
    void shouldAppendApiPrefixToPrefixSoLinksTargetTheMountedRestRoute() {

        final HateoasLinkContextResolver prefixed = new HateoasLinkContextResolver(API_PREFIX);
        bindRequest(new MockHttpServletRequest());

        final String prefix = prefixed.currentRequestUrlPrefix();

        assertThat(prefix).isEqualTo(HTTP_SCHEME + LOCALHOST + API_PREFIX);
    }

    @Test
    void shouldCombineContextPathAndApiPrefixWhenBothArePresent() {

        final HateoasLinkContextResolver prefixed = new HateoasLinkContextResolver(API_PREFIX);
        final MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContextPath(CONTEXT_PATH);
        bindRequest(request);

        final String prefix = prefixed.currentRequestUrlPrefix();

        assertThat(prefix).isEqualTo(HTTP_SCHEME + LOCALHOST + CONTEXT_PATH + API_PREFIX);
    }

    @Test
    void shouldThrowIllegalStateExceptionWhenInvokedOutsideMvcRequestThread() {

        assertThatThrownBy(resolver::currentRequestUrlPrefix).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("HateoasLinkContextResolver invoked outside a Spring MVC request thread");
    }

    private static void bindRequest(final MockHttpServletRequest request) {

        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
}

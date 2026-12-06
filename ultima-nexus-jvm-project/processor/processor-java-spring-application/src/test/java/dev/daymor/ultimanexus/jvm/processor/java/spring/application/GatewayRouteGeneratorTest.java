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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GatewayRouteGenerator}, covering the emitted route
 * locator: the load-balanced target scheme, the strip-prefix filter, and one
 * route per declaration.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GatewayRouteGeneratorTest {

    /** The package the locator is generated into. */
    private static final String PACKAGE = "com.example.gateway";

    /** The simple name of the generated class. */
    private static final String CLASS_NAME = "GatewayApplicationRoutes";

    /** The path pattern most cases route on. */
    private static final String INVOICES_PATH = "/api/invoices/**";

    /** The logical service most cases forward to. */
    private static final String BILLING = "billing";

    /** The load-balanced target the billing routes resolve through. */
    private static final String BILLING_TARGET = "lb://" + BILLING;

    /** The default number of leading segments stripped. */
    private static final int STRIP_ONE = 1;

    @Test
    void shouldForwardToTheLoadBalancedServiceWhenTheRouteIsDeclared() {

        final String code = generate(new GatewayRoute(INVOICES_PATH, BILLING, STRIP_ONE));

        assertThat(code).contains(BILLING_TARGET);
    }

    @Test
    void shouldMatchTheDeclaredPathWhenTheRouteIsDeclared() {

        final String code = generate(new GatewayRoute(INVOICES_PATH, BILLING, STRIP_ONE));

        assertThat(code).contains('"' + INVOICES_PATH + '"');
    }

    @Test
    void shouldStripTheDeclaredPrefixWhenTheRouteIsDeclared() {

        final String code = generate(new GatewayRoute(INVOICES_PATH, BILLING, 2));

        assertThat(code).contains("stripPrefix(2)");
    }

    @Test
    void shouldEmitOneRoutePerDeclaration() {

        final String code = generate(new GatewayRoute(INVOICES_PATH, BILLING, STRIP_ONE),
            new GatewayRoute("/api/shipments/**", "logistics", STRIP_ONE));

        assertThat(code).contains(BILLING_TARGET).contains("lb://logistics");
    }

    @Test
    void shouldDistinguishRouteIdsWhenTwoRoutesTargetTheSameService() {

        final String code = generate(new GatewayRoute(INVOICES_PATH, BILLING, STRIP_ONE),
            new GatewayRoute("/api/credits/**", BILLING, STRIP_ONE));

        assertThat(code).contains("\"billing-0\"").contains("\"billing-1\"");
    }

    @Test
    void shouldRegisterTheLocatorAsConfigurationBean() {

        final String code = generate(new GatewayRoute(INVOICES_PATH, BILLING, STRIP_ONE));

        assertThat(code).contains("@Configuration").contains("@Bean").contains("RouteLocator");
    }

    @Test
    void shouldLeaveTheConfigurationClassExtendableSoSpringCanProxyIt() {

        final String code = generate(new GatewayRoute(INVOICES_PATH, BILLING, STRIP_ONE));

        assertThat(code).doesNotContain("final class");
    }

    private static String generate(final GatewayRoute... routes) {

        return new GatewayRouteGenerator(PACKAGE, CLASS_NAME, List.of(routes)).generate().toString();
    }
}

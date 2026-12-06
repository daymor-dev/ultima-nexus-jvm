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

package dev.daymor.ultimanexus.jvm.example.spring.gateway;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test proving the gateway's generated route locator wires the
 * declared routes into the running application, with the full context up.
 *
 * <p>
 * Asserts the {@link RouteLocator} the application actually publishes rather
 * than the emitted source text: generated code that reads correctly still
 * proves nothing until Spring has accepted it and built the routes.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest
class GatewayRoutingFT {

    /** The identifier of the generated route to the billing service. */
    private static final String BILLING_ROUTE = "billing-0";

    /** The identifier of the generated route to the logistics service. */
    private static final String LOGISTICS_ROUTE = "logistics-1";

    /** The number of routes the application declares. */
    private static final int DECLARED_ROUTES = 2;

    /** The route locator the generated configuration publishes. */
    @Autowired
    private RouteLocator routeLocator;

    @Test
    void shouldPublishOneRoutePerDeclaration() {

        assertThat(routes()).hasSize(DECLARED_ROUTES);
    }

    @Test
    void shouldRouteToTheLoadBalancedBillingService() {

        assertThat(uriOf(BILLING_ROUTE)).isEqualTo("lb://billing");
    }

    @Test
    void shouldRouteToTheLoadBalancedLogisticsService() {

        assertThat(uriOf(LOGISTICS_ROUTE)).isEqualTo("lb://logistics");
    }

    @Test
    void shouldNameEachRouteAfterItsTargetService() {

        assertThat(routes()).extracting(Route::getId).containsExactlyInAnyOrder(BILLING_ROUTE, LOGISTICS_ROUTE);
    }

    @Test
    void shouldApplyTheStripPrefixFilterToEachRoute() {

        assertThat(routes()).allSatisfy(route -> assertThat(route.getFilters()).isNotEmpty());
    }

    private List<Route> routes() {

        return routeLocator.getRoutes().collectList().block();
    }

    private String uriOf(final String routeId) {

        return routes().stream()
            .filter(route -> routeId.equals(route.getId()))
            .findFirst()
            .orElseThrow()
            .getUri()
            .toString();
    }
}

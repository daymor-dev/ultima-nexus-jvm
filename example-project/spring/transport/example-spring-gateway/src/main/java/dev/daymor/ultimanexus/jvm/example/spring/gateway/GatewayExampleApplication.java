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

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import dev.daymor.ultimanexus.jvm.annotation.GenerateGateway;
import dev.daymor.ultimanexus.jvm.annotation.Route;

/**
 * API gateway routing to two backend services.
 *
 * <p>
 * {@link GenerateGateway} emits the route locator from these declarations at
 * compile time. Each {@link Route} names a logical service rather than an
 * address, so the gateway resolves its targets through the registry and
 * follows the fleet as instances come and go.
 * </p>
 *
 * <p>
 * The gateway serves no entities of its own — it forwards. That is why this
 * application declares no {@code @GenerateStack} record, and why the
 * processor rejects combining the two.
 * </p>
 *
 * {@snippet :
 *
 * // Run with: ./gradlew :example-spring-gateway:bootRun
 * // Then: curl http://localhost:8080/api/invoices/1
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootApplication
@GenerateGateway({
    @Route(path = "/api/invoices/**", service = "billing"), @Route(path = "/api/shipments/**", service = "logistics")
})
public final class GatewayExampleApplication {

    private GatewayExampleApplication() {

        // Default constructor
    }

    /**
     * Application entry point.
     *
     * @param args The command-line arguments.
     */
    public static void main(final String[] args) {

        SpringApplication.run(GatewayExampleApplication.class, args);
    }
}

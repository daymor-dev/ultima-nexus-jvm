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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Generates an API gateway that routes to the named backend services.
 *
 * <p>
 * Placed on the application class, {@code @GenerateGateway} turns the
 * application into a gateway: each {@link Route} maps an incoming path
 * prefix onto a logical service name, and the generated routes forward
 * matching requests to whichever instance the active service resolver
 * chooses. Because the target is the same logical name
 * {@link CallHttp} uses, a gateway route follows the fleet as instances come
 * and go, with no address in the source.
 * </p>
 *
 * <p>
 * The gateway is reactive. Its whole job is to wait on downstream I/O while
 * holding many concurrent connections, which is what a reactive server does
 * well and a thread-per-request server does expensively — so the generated
 * gateway runs on the reactive stack regardless of which stack the routed
 * services use.
 * </p>
 *
 * <p>
 * A gateway application routes; it does not serve its own entities. Combining
 * this annotation with entity generation in one application is rejected by
 * the processor rather than silently producing an application that is half
 * proxy and half service.
 * </p>
 *
 * {@snippet :
 * // Routes /api/invoices/** to the "billing" service and /api/shipments/** to "logistics"
 * @SpringBootApplication
 * @GenerateGateway({
 *     @Route(path = "/api/invoices/**", service = "billing"), @Route(path = "/api/shipments/**", service = "logistics")
 * })
 * public class GatewayApplication {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Route
 * @see    CallHttp
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface GenerateGateway {

    /**
     * The routes the gateway serves, each mapping a path prefix onto a
     * logical service name.
     *
     * @return the routes; at least one is required for the gateway to do
     *         anything.
     */
    Route[] value();
}

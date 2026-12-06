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

import java.util.Objects;

/**
 * One resolved gateway route: an incoming path pattern, the logical backend
 * service it forwards to, and how many leading path segments are dropped on
 * the way.
 *
 * <p>
 * The processor-side value read from a {@code @Route} member, kept separate
 * from the annotation so the emitter works from plain data rather than from
 * annotation mirrors.
 * </p>
 *
 * @param  path        the incoming path pattern, for example
 *                     {@code /api/invoices/**}.
 * @param  service     the logical backend service name.
 * @param  stripPrefix the number of leading path segments removed before
 *                     forwarding.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public record GatewayRoute(String path, String service, int stripPrefix) {

    /**
     * Canonical constructor enforcing a usable route.
     *
     * @param path        the incoming path pattern.
     * @param service     the logical backend service name.
     * @param stripPrefix the number of leading segments to strip.
     */
    public GatewayRoute {

        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(service, "service");
    }

    /**
     * Returns the route's identifier in the generated locator, derived from
     * the target service so a gateway's routes are recognisable in gateway
     * metrics and logs.
     *
     * @param  index the route's position, distinguishing several routes to
     *               the same service.
     * @return       the route identifier.
     */
    public String routeId(final int index) {

        return service + '-' + index;
    }
}

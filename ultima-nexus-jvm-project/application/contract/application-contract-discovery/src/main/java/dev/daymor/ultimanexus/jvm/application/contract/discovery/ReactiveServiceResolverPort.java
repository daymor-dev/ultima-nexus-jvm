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

package dev.daymor.ultimanexus.jvm.application.contract.discovery;

import java.util.List;
import java.util.concurrent.Flow;

/**
 * Reactive peer of {@link ServiceResolverPort}, resolving a logical service
 * name without blocking the calling thread.
 *
 * <p>
 * A dynamic discovery backend answers over the network, so on the reactive
 * stack the lookup is itself I/O that must not run on an event loop. This
 * port returns {@link Flow.Publisher} rather than a value for exactly that
 * reason, keeping the resolution inside the reactive chain the outbound call
 * is assembled from.
 * </p>
 *
 * <p>
 * The publisher type is {@code java.util.concurrent.Flow} rather than a
 * Reactor type so the application layer stays free of any reactive-library
 * dependency; the active backend bridges to Reactor at its own boundary.
 * </p>
 *
 * {@snippet :
 * ReactiveServiceResolverPort resolver = ...;
 *
 * Flow.Publisher<ServiceInstance> instance = resolver.resolve("billing");
 * }
 *
 * @author Malcolm Rozé
 * @see    ServiceResolverPort
 * @since  0.9.0
 */
public interface ReactiveServiceResolverPort {

    /**
     * Returns every instance currently registered for the logical service.
     *
     * @param  service the logical service name, never {@code null}.
     * @return         a publisher emitting the known instances as a single
     *                 list, never {@code null}; the list is empty when the
     *                 service is unknown or has no live instance.
     */
    Flow.Publisher<List<ServiceInstance>> instances(String service);

    /**
     * Returns the instance to send the next call to, chosen from
     * {@link #instances(String)} by the active selector.
     *
     * @param  service the logical service name, never {@code null}.
     * @return         a publisher emitting the chosen instance, never
     *                 {@code null}; it fails with a
     *                 {@link ServiceUnavailableException} when the service
     *                 has no live instance to call.
     */
    Flow.Publisher<ServiceInstance> resolve(String service);
}

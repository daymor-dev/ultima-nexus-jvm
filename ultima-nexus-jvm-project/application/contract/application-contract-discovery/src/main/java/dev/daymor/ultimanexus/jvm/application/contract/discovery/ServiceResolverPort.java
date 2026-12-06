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

/**
 * Outbound port that turns a logical service name into the instances
 * currently serving it.
 *
 * <p>
 * The single seam between the framework's outbound HTTP call and whichever
 * discovery backend is active. {@code @CallHttp(service = "billing")} names
 * a service, never a URL; this port is what makes that indirection mean
 * something at runtime. The default backend answers from static
 * {@code ultima-nexus.http.services.*} configuration, so an application
 * with no registry keeps working unchanged; a dynamic backend
 * (Consul, Eureka, Kubernetes) implements the same port and takes over
 * without regenerating a line of code.
 * </p>
 *
 * <p>
 * {@link #instances(String)} returns every known instance so a caller can
 * load-balance across them, while {@link #resolve(String)} applies the
 * active {@link InstanceSelector} and returns the one to call. Resolution
 * happens per request rather than once at startup: a registry's answer
 * changes as instances come and go, so caching a base URL for the lifetime
 * of the client would pin traffic to an instance that may already be gone.
 * </p>
 *
 * {@snippet :
 * ServiceResolverPort resolver = ...;
 *
 * ServiceInstance instance = resolver.resolve("billing");
 * String target = instance.baseUrl() + "/invoices";
 * }
 *
 * @author Malcolm Rozé
 * @see    ServiceInstance
 * @see    InstanceSelector
 * @since  0.9.0
 */
public interface ServiceResolverPort {

    /**
     * Returns every instance currently registered for the logical service.
     *
     * @param  service the logical service name, never {@code null}.
     * @return         the known instances, never {@code null}; empty when
     *                 the service is unknown or has no live instance.
     */
    List<ServiceInstance> instances(String service);

    /**
     * Returns the instance to send the next call to, chosen from
     * {@link #instances(String)} by the active selector.
     *
     * @param  service                     the logical service name, never
     *                                     {@code null}.
     * @return                             the chosen instance, never
     *                                     {@code null}.
     * @throws ServiceUnavailableException when the service has no live
     *                                     instance to call.
     */
    ServiceInstance resolve(String service);
}

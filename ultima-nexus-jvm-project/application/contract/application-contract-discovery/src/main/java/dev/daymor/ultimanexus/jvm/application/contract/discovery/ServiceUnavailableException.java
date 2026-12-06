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

import java.io.Serial;

/**
 * Thrown when a logical service name resolves to no live instance.
 *
 * <p>
 * Raised by {@link ServiceResolverPort#resolve(String)} when the service is
 * unknown to the active discovery backend, or is known but currently has no
 * instance that can be called. Both cases are the same thing from the
 * caller's point of view — the call cannot be made — so they share one
 * exception carrying the service name that failed to resolve.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     ServiceInstance instance = resolver.resolve("billing");
 * } catch (ServiceUnavailableException exception) {
 *
 *     // No billing instance is registered right now.
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ServiceResolverPort
 * @since  0.9.0
 */
public class ServiceUnavailableException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /** The logical service name that could not be resolved. */
    private final String service;

    /**
     * Creates an exception for a service that resolved to no instance.
     *
     * @param serviceName the logical service name.
     * @param message     the detail message.
     */
    public ServiceUnavailableException(final String serviceName, final String message) {

        super(message);
        this.service = serviceName;
    }

    /**
     * Creates the failure raised when a discovery registry knows of no live
     * instance for the service.
     *
     * @param  serviceName the logical service name.
     * @return             the failure to raise.
     */
    public static ServiceUnavailableException notRegistered(final String serviceName) {

        return new ServiceUnavailableException(serviceName,
            "Service '" + serviceName + "' has no registered instance in the discovery registry");
    }

    /**
     * Creates the failure raised when no base URL is configured for the
     * service, naming the property that supplies one.
     *
     * @param  serviceName the logical service name.
     * @return             the failure to raise.
     */
    public static ServiceUnavailableException notConfigured(final String serviceName) {

        return new ServiceUnavailableException(serviceName,
            "No base URL configured for HTTP service '"
                + serviceName
                + "' (set ultima-nexus.http.services."
                + serviceName
                + ".base-url)");
    }

    /**
     * Returns the logical service name that could not be resolved.
     *
     * @return the logical service name.
     */
    public String getService() {

        return service;
    }
}

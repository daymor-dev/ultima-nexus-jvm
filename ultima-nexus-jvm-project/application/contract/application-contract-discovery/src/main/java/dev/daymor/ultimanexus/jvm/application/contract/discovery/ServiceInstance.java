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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * A vendor-neutral running instance of a logical service.
 *
 * <p>
 * The immutable carrier a {@link ServiceResolverPort} answers with. It is
 * deliberately narrower than a registry's native instance type: the only
 * thing the framework's outbound HTTP call needs is a {@code baseUrl} to
 * send to, plus enough identity ({@code service}, {@code instanceId}) to
 * report and to load-balance across. Registry-specific detail (health
 * status, zone, revision, …) travels in {@code metadata} without widening
 * the contract, so a Consul, Eureka, or Kubernetes backend maps onto the
 * same record.
 * </p>
 *
 * <p>
 * The base URL is stored with any trailing slash removed, so joining it
 * with a request path that starts with {@code /} never produces a double
 * slash — the two halves come from different places (configuration or a
 * registry, versus the {@code @CallHttp(path = …)} annotation) and neither
 * side can see the other's trailing-slash convention.
 * </p>
 *
 * {@snippet :
 *
 * ServiceInstance instance = ServiceInstance.of("billing", "https://billing-7f9c.internal:8443");
 *
 * String baseUrl = instance.baseUrl(); // https://billing-7f9c.internal:8443
 * }
 *
 * @param  service    the logical service name this instance serves.
 * @param  instanceId the identity of this instance within the service,
 *                    unique enough to distinguish it from its peers.
 * @param  baseUrl    the absolute base URL calls to this instance are sent
 *                    to, without a trailing slash.
 * @param  metadata   registry-supplied detail about the instance; never
 *                    {@code null}, possibly empty, iteration-order
 *                    preserved.
 * @author            Malcolm Rozé
 * @see               ServiceResolverPort
 * @since             0.9.0
 */
public record ServiceInstance(String service, String instanceId, String baseUrl, Map<String, String> metadata) {

    /** The trailing character stripped from a base URL so path joins never double it. */
    private static final char TRAILING_SLASH = '/';

    /** The component name reported when the base URL is missing. */
    private static final String BASE_URL_COMPONENT = "baseUrl";

    /**
     * Canonical constructor enforcing non-null components, normalising the
     * base URL's trailing slash, and copying the metadata defensively while
     * preserving iteration order.
     *
     * @param service    the logical service name.
     * @param instanceId the instance identity.
     * @param baseUrl    the instance base URL.
     * @param metadata   the registry-supplied metadata.
     */
    public ServiceInstance {

        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(instanceId, "instanceId");
        Objects.requireNonNull(baseUrl, BASE_URL_COMPONENT);
        Objects.requireNonNull(metadata, "metadata");
        baseUrl = stripTrailingSlash(baseUrl);
        metadata = Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
    }

    /**
     * Creates an instance whose identity is its base URL, for a backend
     * that has no richer identifier to offer.
     *
     * @param  service the logical service name.
     * @param  baseUrl the instance base URL.
     * @return         the instance, carrying no metadata.
     */
    public static ServiceInstance of(final String service, final String baseUrl) {

        Objects.requireNonNull(baseUrl, BASE_URL_COMPONENT);
        return new ServiceInstance(service, baseUrl, baseUrl, Map.of());
    }

    private static String stripTrailingSlash(final String url) {

        if (!url.isEmpty() && url.charAt(url.length() - 1) == TRAILING_SLASH) {

            return url.substring(0, url.length() - 1);
        }
        return url;
    }
}

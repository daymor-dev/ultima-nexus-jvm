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

package dev.daymor.ultimanexus.jvm.configuration.spring.http;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Runtime configuration for the framework's outbound HTTP clients,
 * bound from {@code ultima-nexus.http.*}.
 *
 * <p>
 * Whether an entity calls out over HTTP at all is decided by the
 * {@code @CallHttp} annotation on its source record — these properties
 * govern only the client backend and the per-service connection details.
 * The {@code @CallHttp(service = "…")} logical name is the key under
 * {@code services}: its {@code base-url} is where calls for that service
 * go, never a URL hardcoded in the annotation, and its
 * {@code connect-timeout} and {@code read-timeout} bound every call to it
 * through the framework's blocking and reactive clients. The {@code RestClient}
 * backend is the default; an alternative backend takes over by declaring
 * its own {@link dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientPort}.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.http.services.billing.base-url=https://billing.internal
 * ultima-nexus.http.services.billing.read-timeout=5s
 *
 * # A statically configured fleet the client load-balances across:
 * ultima-nexus.http.services.shipping.base-urls[0]=https://shipping-1.internal
 * ultima-nexus.http.services.shipping.base-urls[1]=https://shipping-2.internal
 * }
 *
 * @param  services the per-service connection details, keyed by the
 *                  logical service name used in {@code @CallHttp}.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.http")
public record HttpClientProperties(Map<String, Service> services) {

    /**
     * Canonical constructor applying an empty service map when none is
     * configured and copying it defensively, preserving iteration order.
     *
     * @param services the configured per-service details, or {@code null}
     *                 for none.
     */
    public HttpClientProperties {

        if (services == null) {

            services = Map.of();
        } else {

            services = Collections.unmodifiableMap(new LinkedHashMap<>(services));
        }
    }

    /**
     * Returns the configured instance base URLs keyed by logical service
     * name.
     *
     * <p>
     * A service may be configured with a single {@code base-url} or with a
     * list of {@code base-urls}; both arrive here as a list so the caller
     * load-balances across a statically configured fleet the same way it
     * would across a discovered one. When both are set the singular value
     * leads, so adding a second address never silently reorders traffic
     * away from the original one.
     * </p>
     *
     * @return the service-to-base-URLs map, never {@code null}.
     */
    public Map<String, List<String>> baseUrls() {

        final Map<String, List<String>> baseUrls = new LinkedHashMap<>();
        services.forEach((service, details) -> {

            final List<String> urls = details.allBaseUrls();

            if (!urls.isEmpty()) {

                baseUrls.put(service, urls);
            }
        });
        return Collections.unmodifiableMap(baseUrls);
    }

    /**
     * Connection details for a single downstream service.
     *
     * @param  baseUrl        the service base URL; request paths are
     *                        resolved against it. Use this when the service
     *                        has one fixed address.
     * @param  baseUrls       additional base URLs the service answers on,
     *                        for a statically configured fleet the client
     *                        load-balances across without a registry.
     * @param  connectTimeout how long establishing a connection to this
     *                        service may take; applied to both the blocking
     *                        and the reactive client.
     * @param  readTimeout    how long a response from this service may take;
     *                        applied to both the blocking and the reactive
     *                        client.
     * @author                Malcolm Rozé
     * @since                 0.9.0
     */
    public record Service(
        @Nullable String baseUrl, List<String> baseUrls, @DefaultValue("2s") Duration connectTimeout,
        @DefaultValue("30s") Duration readTimeout) {

        /**
         * Canonical constructor applying an empty list when no additional
         * base URLs are configured and copying it defensively.
         *
         * @param baseUrl        the single service base URL, or
         *                       {@code null}.
         * @param baseUrls       the additional base URLs, or {@code null}
         *                       for none.
         * @param connectTimeout the connection timeout.
         * @param readTimeout    the read timeout.
         */
        public Service {

            if (baseUrls == null) {

                baseUrls = List.of();
            } else {

                baseUrls = List.copyOf(baseUrls);
            }
        }

        /**
         * Returns every base URL this service answers on, the singular
         * {@code base-url} first.
         *
         * @return the base URLs, never {@code null}, possibly empty.
         */
        public List<String> allBaseUrls() {

            final List<String> all = new ArrayList<>(baseUrls.size() + 1);

            if (baseUrl != null) {

                all.add(baseUrl);
            }
            all.addAll(baseUrls);
            return Collections.unmodifiableList(all);
        }
    }
}

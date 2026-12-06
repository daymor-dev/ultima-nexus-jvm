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

package dev.daymor.ultimanexus.jvm.configuration.spring.webhook;

import java.net.InetAddress;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointPolicy;

/**
 * Which endpoints a webhook subscription may name.
 *
 * <p>
 * The defaults refuse everything that is not an {@code https} endpoint on a public address, and follow no
 * redirect. A deployment whose subscribers live on its own network opts in, explicitly, to the broader setting it
 * needs.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.webhook.endpoint.allowed-schemes=https,http
 * ultima-nexus.webhook.endpoint.allow-private-addresses=true
 * }
 *
 * @param  allowedSchemes        the comma-separated URI schemes an endpoint may use; {@code https} only by default.
 * @param  allowPrivateAddresses whether loopback, private, link-local (the cloud metadata service) and other
 *                               non-public addresses are accepted; {@code false} by default.
 * @param  followRedirects       whether a delivery follows redirects; {@code false} by default, since the location
 *                               a redirect names is not checked.
 * @author                       Malcolm Rozé
 * @see                          WebhookEndpointPolicy
 * @since                        0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.webhook.endpoint")
public record WebhookEndpointProperties(
    @DefaultValue("https") String allowedSchemes, @DefaultValue("false") boolean allowPrivateAddresses,
    @DefaultValue("false") boolean followRedirects) {

    /**
     * Builds the endpoint policy these settings describe.
     *
     * @return the policy the registration controllers and the dispatchers apply.
     */
    public WebhookEndpointPolicy toPolicy() {

        final Set<String> schemes = Arrays.stream(allowedSchemes.split(","))
            .map(String::strip)
            .filter(scheme -> !scheme.isEmpty())
            .map(scheme -> scheme.toLowerCase(Locale.ROOT))
            .collect(Collectors.toUnmodifiableSet());
        return new WebhookEndpointPolicy(schemes, allowPrivateAddresses, followRedirects, InetAddress::getAllByName);
    }
}

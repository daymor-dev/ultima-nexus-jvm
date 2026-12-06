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

import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.http.client.HttpRedirects;
import org.springframework.boot.http.client.InetAddressFilter;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointPolicy;

/**
 * Applies a {@link WebhookEndpointPolicy} to the settings of the HTTP client that delivers webhooks.
 *
 * <p>
 * Checking the endpoint before the request leaves a gap: the client resolves the host itself, and a host that
 * answers differently the second time (DNS rebinding) would be connected to at an address nothing checked. The
 * policy's address check is therefore also installed as the client's connect-time {@link InetAddressFilter},
 * which sees the address the connection is actually made to. Redirects, whose location nothing has checked, are
 * not followed unless the policy allows them.
 * </p>
 *
 * {@snippet :
 *
 * HttpClientSettings restricted = WebhookClientSettings.restrict(HttpClientSettings.defaults(), policy);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookEndpointPolicy
 * @since  0.9.0
 */
public final class WebhookClientSettings {

    private WebhookClientSettings() {

        // Not instantiable
    }

    /**
     * Returns the settings restricted to what the policy accepts.
     *
     * @param  settings the settings the delivery client would otherwise use.
     * @param  policy   the endpoint policy.
     * @return          the settings with the connect-time address filter and the redirect behaviour of the policy.
     */
    public static HttpClientSettings restrict(final HttpClientSettings settings, final WebhookEndpointPolicy policy) {

        final HttpRedirects redirects;

        if (policy.followRedirects()) {

            redirects = HttpRedirects.FOLLOW_WHEN_POSSIBLE;
        } else {

            redirects = HttpRedirects.DONT_FOLLOW;
        }
        final HttpClientSettings redirecting = settings.withRedirects(redirects);

        if (policy.allowsPrivateAddresses()) {

            return redirecting;
        }
        return redirecting.withInetAddressFilter(InetAddressFilter.adapt(policy::permitsAddress));
    }
}

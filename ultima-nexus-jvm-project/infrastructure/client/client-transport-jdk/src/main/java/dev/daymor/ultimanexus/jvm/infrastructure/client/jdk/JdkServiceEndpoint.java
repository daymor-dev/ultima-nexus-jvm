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

package dev.daymor.ultimanexus.jvm.infrastructure.client.jdk;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Where a logical service answers and how {@link JdkHttpClientTransport} calls
 * it.
 *
 * <p>
 * The {@link HttpClient} carries the service's connect timeout, which the JDK
 * fixes per client; services sharing a connect timeout can share one client.
 * The read timeout bounds how long a request/response call waits for the
 * response to arrive. It is not applied to a Server-Sent-Events stream, which
 * stays open for as long as the consumer listens.
 * </p>
 *
 * {@snippet :
 *
 * HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build();
 *
 * JdkServiceEndpoint companies = new JdkServiceEndpoint("https://api.example.com", client, Duration.ofSeconds(5));
 * }
 *
 * @param  baseUrl     the service base URL request paths are appended to,
 *                     never {@code null}.
 * @param  httpClient  the client calls to the service are sent through, never
 *                     {@code null}.
 * @param  readTimeout how long a request/response call waits for the response,
 *                     or {@code null} to wait as long as the client does.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public record JdkServiceEndpoint(String baseUrl, HttpClient httpClient, @Nullable Duration readTimeout) {

    /**
     * Canonical constructor rejecting a missing base URL or client.
     *
     * @param baseUrl     the service base URL, never {@code null}.
     * @param httpClient  the client calls are sent through, never
     *                    {@code null}.
     * @param readTimeout the response timeout, or {@code null} for none.
     */
    public JdkServiceEndpoint {

        Objects.requireNonNull(baseUrl, "baseUrl");
        Objects.requireNonNull(httpClient, "httpClient");
    }
}

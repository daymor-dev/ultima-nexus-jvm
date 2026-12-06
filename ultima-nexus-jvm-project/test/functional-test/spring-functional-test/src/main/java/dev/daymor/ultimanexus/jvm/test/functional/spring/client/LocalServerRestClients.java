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

package dev.daymor.ultimanexus.jvm.test.functional.spring.client;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * {@link RestClient} builders for a functional test that calls the application it started.
 *
 * <p>
 * {@code RestClient.builder()} on its own uses the JDK {@link HttpClient}, which asks to upgrade every
 * cleartext connection to HTTP/2. The framework enables HTTP/2 on the embedded server, so the upgrade
 * succeeds, and the JDK client then fails a request that carries a body with {@code RST_STREAM}. The
 * framework's own clients speak HTTP/1.1 to {@code http://} addresses for that reason; a test calling the
 * application it started does the same through this builder. The client is shared, so a suite opens one
 * connection pool rather than one per test.
 * </p>
 *
 * <p>
 * Every request is bounded: a connection gets ten seconds and a response a minute.
 * Without a bound, an application that never answers — a request whose
 * handler failed on a thread nothing reports from — leaves the test waiting for ever, and the test JVM
 * never exits; with one, the same fault fails the test that met it.
 * </p>
 *
 * {@snippet :
 *
 * ClientTransport transport
 *     = new RestClientTransport(LocalServerRestClients.builder().defaultHeader("Authorization", "Bearer " + token),
 *         codec, Map.of("order", "http://localhost:" + port + "/api"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class LocalServerRestClients {

    /** Seconds a connection to the local server may take. */
    private static final int CONNECT_SECONDS = 10;

    /** Seconds the local server may take to answer a request. */
    private static final int RESPONSE_SECONDS = 60;

    /** One HTTP/1.1 client for every builder: its connection pool outlives a single test. */
    private static final HttpClient HTTP_1_1 = HttpClient.newBuilder()
        .version(HttpClient.Version.HTTP_1_1)
        .connectTimeout(Duration.ofSeconds(CONNECT_SECONDS))
        .build();

    private LocalServerRestClients() {

        // Not instantiable
    }

    /**
     * Returns a new builder whose requests reach the local server over HTTP/1.1.
     *
     * {@snippet :
     *
     * RestClient client = LocalServerRestClients.builder().baseUrl("http://localhost:" + port).build();
     * }
     *
     * @return a new builder, never {@code null}.
     */
    public static RestClient.Builder builder() {

        final JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(HTTP_1_1);
        requests.setReadTimeout(Duration.ofSeconds(RESPONSE_SECONDS));

        return RestClient.builder().requestFactory(requests);
    }
}

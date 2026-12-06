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

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientStreamTransport;

/**
 * {@link ClientStreamTransport} backed by the JDK {@link HttpClient}: opens a
 * logical service's Server-Sent-Events change feed and signals each event.
 *
 * <p>
 * The long-lived peer of {@link JdkHttpClientTransport}, deliberately a
 * separate type: a stream transport is not a request/response transport, so
 * an application holding both never sees two candidates for either role. Each
 * service's feed is opened through its {@link JdkServiceEndpoint}'s client, so
 * the service's connect timeout applies; its read timeout does not, because a
 * change feed stays open for as long as the consumer listens. A feed at an
 * {@code http://} base URL is opened over HTTP/1.1, never through the
 * deprecated cleartext {@code h2c} upgrade.
 * </p>
 *
 * <p>
 * The transport owns the clients its endpoints carry: {@link #close()} shuts
 * each of them down at once, cancelling every feed still open, so a client's
 * selector thread and connections do not outlive the application that created
 * it. Spring closes a transport registered as a bean when its context closes.
 * </p>
 *
 * {@snippet :
 *
 * HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
 *
 * ClientStreamTransport transport = new JdkHttpClientStreamTransport(
 *     Map.of("companies", new JdkServiceEndpoint("https://api.example.com", client, null)));
 *
 * ClientStreamTransport.StreamSubscription subscription
 *     = transport.stream("companies", "/companies/events", view::refresh);
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientStreamTransport
 * @since  0.9.0
 */
public final class JdkHttpClientStreamTransport implements ClientStreamTransport, AutoCloseable {

    /** The Server-Sent-Events line prefix marking the event kind. */
    private static final String EVENT_PREFIX = "event:";

    /** Logical service name to where it answers and how it is called. */
    private final JdkServiceEndpoints endpoints;

    /**
     * Creates a stream transport over the given per-service endpoints.
     *
     * {@snippet :
     *
     * ClientStreamTransport transport = new JdkHttpClientStreamTransport(
     *     Map.of("companies", new JdkServiceEndpoint("https://api.example.com", HttpClient.newHttpClient(), null)));
     * }
     *
     * @param endpoints logical service name to where it answers and how it is
     *                  called, never {@code null}.
     */
    public JdkHttpClientStreamTransport(final Map<String, JdkServiceEndpoint> endpoints) {

        this.endpoints = new JdkServiceEndpoints(endpoints);
    }

    @Override
    public StreamSubscription stream(final String service, final String path, final Runnable onEvent) {

        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(onEvent, "onEvent");
        final JdkServiceEndpoint endpoint = endpoints.endpointFor(service);
        final URI streamUri = URI.create(endpoint.baseUrl() + path);
        final HttpRequest request
            = JdkServiceEndpoints.requestTo(streamUri).header("Accept", "text/event-stream").GET().build();
        final CompletableFuture<HttpResponse<Void>> exchange = endpoint.httpClient()
            .sendAsync(request, HttpResponse.BodyHandlers.fromLineSubscriber(new EventSubscriber(onEvent)));
        return () -> {

            exchange.cancel(true);
        };
    }

    /**
     * Shuts every client the endpoints carry down immediately, cancelling the
     * feeds still open: a change feed never completes on its own, so an orderly
     * shutdown waiting for it would never return.
     *
     * {@snippet :
     *
     * try (JdkHttpClientStreamTransport transport = new JdkHttpClientStreamTransport(endpoints)) {
     *
     *     transport.stream("companies", "/companies/events", view::refresh);
     * }
     * }
     */
    @Override
    public void close() {

        endpoints.clients().forEach(HttpClient::shutdownNow);
    }

    /**
     * The {@link Flow.Subscriber} translating each {@code event:} line a streamed
     * response emits into a change signal.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class EventSubscriber implements Flow.Subscriber<String> {

        /** The signal run once per emitted event kind. */
        private final Runnable onEvent;

        EventSubscriber(final Runnable signal) {

            this.onEvent = signal;
        }

        @Override
        public void onSubscribe(final Flow.Subscription subscription) {

            subscription.request(Long.MAX_VALUE);
        }

        @Override
        public void onNext(final String line) {

            if (line.startsWith(EVENT_PREFIX)) {

                onEvent.run();
            }
        }

        @Override
        public void onError(final Throwable throwable) {

            // A dropped connection stops the signals; the consumer re-subscribes when it next needs live updates.
        }

        @Override
        public void onComplete() {

            // The server closed the stream; no further signals until the consumer re-subscribes.
        }
    }
}

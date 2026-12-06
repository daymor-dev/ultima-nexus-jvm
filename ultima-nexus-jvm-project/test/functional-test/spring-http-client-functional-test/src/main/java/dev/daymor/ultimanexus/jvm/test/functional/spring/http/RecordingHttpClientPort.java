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

package dev.daymor.ultimanexus.jvm.test.functional.spring.http;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientPort;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpRequest;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpResponse;

/**
 * An {@link HttpClientPort} that records every outbound request and answers it
 * locally, so a functional test exercises the real {@code @CallHttp} write path
 * without a downstream service.
 *
 * <p>
 * The generated stack calls the downstream service through this neutral port,
 * so substituting it leaves every layer above — controller, input adapter,
 * service weave, output port — running exactly as it does in production. Only
 * the socket is replaced. The recorded requests let a test assert that the
 * side-effect fired, with the method, service, path, and body the service
 * layer built.
 * </p>
 *
 * <p>
 * The stub echoes the request body back as the response body with a {@code 200}
 * status, which is what the generated adapter expects of a successful call.
 * </p>
 *
 * {@snippet :
 * @SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
 * @Import({
 *     PostgresContainerTestConfig.class, HttpClientStubTestConfig.class
 * })
 * class ShipmentFT {
 *
 *     @Autowired
 *     private RecordingHttpClientPort httpClient;
 *
 *     @Test
 *     void shouldCallDownstreamWhenSaving() {
 *
 *         // ... POST /api/shipments ...
 *         assertThat(httpClient.requests()).singleElement()
 *             .satisfies(request -> assertThat(request.path()).isEqualTo("/shipments"));
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpClientStubTestConfig
 * @since  0.9.0
 */
public final class RecordingHttpClientPort implements HttpClientPort {

    /** The HTTP status the stub answers every recorded request with. */
    private static final int OK = 200;

    /** Every request the application sent through this port, in call order. */
    private final List<HttpRequest> recorded = new CopyOnWriteArrayList<>();

    @Override
    public <T> HttpResponse<T> send(final HttpRequest request, final Class<T> responseType) {

        recorded.add(request);
        final Object body = request.body();

        // The generated adapter sends the entity and reads the same type back, so the echo is
        // type-correct. A caller that expects a different response type gets an empty body rather
        // than a ClassCastException, which keeps the stub usable for any @CallHttp shape.
        if (responseType.isInstance(body)) {

            return HttpResponse.of(OK, responseType.cast(body));
        }
        return HttpResponse.of(OK, null);
    }

    /**
     * Returns every request the application sent, in call order.
     *
     * @return an unmodifiable view of the recorded requests.
     */
    public List<HttpRequest> requests() {

        return Collections.unmodifiableList(recorded);
    }

    /** Discards the recorded requests, so each test starts from a clean slate. */
    public void reset() {

        recorded.clear();
    }
}

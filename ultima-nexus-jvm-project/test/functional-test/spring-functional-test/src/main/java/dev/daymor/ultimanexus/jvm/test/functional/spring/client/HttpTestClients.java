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

import java.time.Duration;

import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.test.web.servlet.client.RestTestClient;

/**
 * Binds a Spring test client to the neutral {@link HttpTestClient}.
 *
 * <p>
 * A functional test autowires whichever client its stack provides and hands it here; everything past
 * that point is written against the neutral interface and runs on either stack.
 * </p>
 *
 * {@snippet :
 *
 * @Autowired
 * private RestTestClient restTestClient;
 *
 * @Override
 * public HttpTestClient getClient() {
 *
 *     return HttpTestClients.of(restTestClient);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpTestClient
 * @since  0.9.0
 */
public final class HttpTestClients {

    /** The most bytes a reactive client buffers of one response: 4 MiB. */
    public static final int MAX_BODY_BYTES = 4 * 1024 * 1024;

    /**
     * How long a reactive client waits for a response: one minute. The first request for the OpenAPI document builds
     * it lazily, which on a loaded machine outlasts the 5 second default of the test client.
     */
    public static final Duration RESPONSE_TIMEOUT = Duration.ofMinutes(1);

    private HttpTestClients() {

        // Not instantiable
    }

    /**
     * Binds a servlet client.
     *
     * {@snippet :
     *
     * final HttpTestClient client = HttpTestClients.of(restTestClient);
     * }
     *
     * @param  client The servlet test client to drive.
     * @return        The neutral view of it.
     */
    public static HttpTestClient of(final RestTestClient client) {

        return new RestTestClientAdapter(client);
    }

    /**
     * Binds a reactive client.
     *
     * {@snippet :
     *
     * final HttpTestClient client = HttpTestClients.of(webTestClient);
     * }
     *
     * <p>
     * The client buffers up to {@value #MAX_BODY_BYTES} bytes of a response: the OpenAPI document of an application
     * with many entities outgrows the 256 KiB default of the codec, and a test reading it must not fail on the size
     * of the document, and waits up to {@link #RESPONSE_TIMEOUT} for a response.
     * </p>
     *
     * @param  client The reactive test client to drive.
     * @return        The neutral view of it.
     */
    public static HttpTestClient of(final WebTestClient client) {

        return new WebTestClientAdapter(client.mutate()
            .codecs(codecs -> codecs.defaultCodecs().maxInMemorySize(MAX_BODY_BYTES))
            .responseTimeout(RESPONSE_TIMEOUT)
            .build());
    }
}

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

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.Locale;

import com.jayway.jsonpath.JsonPath;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * A real downstream HTTP service a functional test points the application's
 * outbound HTTP calls at: a WireMock server in a container, driven through its
 * admin API.
 *
 * <p>
 * Every call is answered {@code 200} by default, so the generated write
 * suites run the application's real HTTP client end to end. A test makes one
 * endpoint fail with {@link #refuseWith(String, String, int)} and counts what
 * reached the service with {@link #requestCount(String, String)};
 * {@link #reset()} restores the default and clears the recorded requests.
 * Unlike a stub standing in for the client, the request crosses a socket and
 * the response status is read by the client the application ships with.
 * </p>
 *
 * {@snippet :
 * HttpDownstream downstream = HttpDownstream.start();
 * downstream.refuseWith("POST", "/quotes", 503);
 * long calls = downstream.requestCount("POST", "/quotes");
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpDownstreamTestConfig
 * @since  0.9.0
 */
public final class HttpDownstream implements AutoCloseable {

    /** The server image, pinned so a test run never picks up a new server release unannounced. */
    private static final String IMAGE = "wiremock/wiremock:3.13.1";

    /** The port the server listens on inside its container. */
    private static final int PORT = 8080;

    /** The status every call is answered with unless a test says otherwise. */
    private static final int DEFAULT_STATUS = 200;

    /** The priority of the default answer; a lower number wins, so a test's stub overrides it. */
    private static final int DEFAULT_PRIORITY = 10;

    /** The priority of a stub a test registers. */
    private static final int STUB_PRIORITY = 1;

    /** The server's fault closing the connection before any response is written. */
    private static final String CONNECTION_FAULT = "CONNECTION_RESET_BY_PEER";

    /** The admin path registering a stub. */
    private static final String MAPPINGS_PATH = "/__admin/mappings";

    /** The admin path counting recorded requests. */
    private static final String COUNT_PATH = "/__admin/requests/count";

    /** The admin path discarding every stub and recorded request. */
    private static final String RESET_PATH = "/__admin/reset";

    /** The lowest status an admin call answers with when it was refused. */
    private static final int FIRST_REFUSAL_STATUS = 300;

    /** The prefix of every admin-call failure message. */
    private static final String ADMIN_CALL = "The downstream admin call ";

    /** The longest an admin call may take; the server answers from memory. */
    private static final Duration ADMIN_TIMEOUT = Duration.ofSeconds(5);

    /** The container running the server. */
    private final GenericContainer<?> container;

    /** The client the admin API is called through. */
    private final HttpClient admin;

    private HttpDownstream() {

        this.container = new GenericContainer<>(DockerImageName.parse(IMAGE)).withExposedPorts(PORT)
            .withCommand("--disable-banner")
            .waitingFor(Wait.forHttp(MAPPINGS_PATH).forStatusCode(DEFAULT_STATUS));
        this.admin = HttpClient.newBuilder().connectTimeout(ADMIN_TIMEOUT).build();
    }

    /**
     * Starts a server answering every call {@code 200}.
     *
     * {@snippet :
     *
     * try (HttpDownstream downstream = HttpDownstream.start()) {
     *
     *     String baseUrl = downstream.baseUrl();
     * }
     * }
     *
     * @return the running downstream service
     */
    public static HttpDownstream start() {

        final HttpDownstream downstream = new HttpDownstream();
        downstream.container.start();
        downstream.reset();
        return downstream;
    }

    /**
     * Returns the base URL the application reaches the service at.
     *
     * @return the base URL, without a trailing slash
     */
    public String baseUrl() {

        return "http://" + container.getHost() + ":" + container.getMappedPort(PORT);
    }

    /**
     * Discards every stub a test registered and every recorded request, and
     * restores the default {@code 200} answer.
     */
    public void reset() {

        post(RESET_PATH, "");
        post(MAPPINGS_PATH, stub("ANY", "\"urlPattern\":\".*\"", statusResponse(DEFAULT_STATUS), DEFAULT_PRIORITY));
    }

    /**
     * Makes the service answer every call of a method to a path with a status.
     *
     * @param method the HTTP method, for example {@code "POST"}
     * @param path   the request path, for example {@code "/quotes"}
     * @param status the status to answer with, for example {@code 503}
     */
    public void refuseWith(final String method, final String path, final int status) {

        post(MAPPINGS_PATH, stub(method, urlMatcher(path), statusResponse(status), STUB_PRIORITY));
    }

    /**
     * Makes the service reset the connection of every call of a method to a
     * path before answering, so the caller sees a transport failure rather than
     * a status.
     *
     * {@snippet :
     *
     * downstream.dropConnection("POST", "/quotes");
     * }
     *
     * @param method the HTTP method, for example {@code "POST"}
     * @param path   the request path, for example {@code "/quotes"}
     */
    public void dropConnection(final String method, final String path) {

        post(MAPPINGS_PATH, stub(method, urlMatcher(path), "{\"fault\":\"" + CONNECTION_FAULT + "\"}", STUB_PRIORITY));
    }

    /**
     * Counts the calls of a method to a path the service received since the
     * last {@link #reset()}.
     *
     * @param  method the HTTP method, for example {@code "POST"}
     * @param  path   the request path, for example {@code "/quotes"}
     * @return        the number of matching calls received
     */
    public long requestCount(final String method, final String path) {

        final String body
            = post(COUNT_PATH, "{\"method\":\"" + method.toUpperCase(Locale.ROOT) + "\"," + urlMatcher(path) + "}");
        final Number count = JsonPath.read(body, "$.count");
        return count.longValue();
    }

    /**
     * Closes the admin client and stops the server.
     */
    @Override
    public void close() {

        admin.close();
        container.stop();
    }

    private static String urlMatcher(final String path) {

        return "\"url\":\"" + path + "\"";
    }

    private static String statusResponse(final int status) {

        return "{\"status\":" + status + "}";
    }

    private static
        String stub(final String method, final String urlMatcher, final String response, final int priority) {

        return "{\"priority\":"
            + priority
            + ",\"request\":{\"method\":\""
            + method
            + "\","
            + urlMatcher
            + "},\"response\":"
            + response
            + "}";
    }

    private String post(final String path, final String json) {

        final HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
            .timeout(ADMIN_TIMEOUT)
            .header("Content-Type", "application/json")
            .POST(BodyPublishers.ofString(json))
            .build();

        try {

            final HttpResponse<String> response = admin.send(request, BodyHandlers.ofString());

            if (response.statusCode() >= FIRST_REFUSAL_STATUS) {

                throw new IllegalStateException(
                    ADMIN_CALL + path + " answered " + response.statusCode() + ": " + response.body());
            }
            return response.body();
        } catch (final IOException exception) {

            throw new IllegalStateException(ADMIN_CALL + path + " failed", exception);
        } catch (final InterruptedException exception) {

            Thread.currentThread().interrupt();
            throw new IllegalStateException(ADMIN_CALL + path + " was interrupted", exception);
        }
    }
}

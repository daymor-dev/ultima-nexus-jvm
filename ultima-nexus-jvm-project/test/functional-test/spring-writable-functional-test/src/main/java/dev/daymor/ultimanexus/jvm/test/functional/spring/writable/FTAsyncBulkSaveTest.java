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

package dev.daymor.ultimanexus.jvm.test.functional.spring.writable;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Functional test interface for an asynchronous bulk save (POST) endpoint.
 *
 * <p>
 * An entity that flips its bulk create to {@code @Async} answers
 * {@code POST /{collection}/bulk} with {@code 202 Accepted} and a
 * {@code Location} header pointing at a job-status resource under
 * {@code /async/jobs/}, rather than the synchronous {@code 200 OK}. The
 * per-request preferences and effective limits are still resolved on the
 * request thread; only the persist runs off it. This suite asserts that
 * accepted-and-dispatched contract; the framework's own async-engine tests
 * verify the job reaches a terminal state.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class ConsignmentFT implements FTAsyncBulkSaveTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/consignments";
 *     }
 *
 *     @Override
 *     public String getValidBulkSaveBody() {
 *
 *         return "{\"items\":[{\"reference\":\"CN-1\"},{\"reference\":\"CN-2\"}]}";
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTWritableTestBase
 * @since  0.9.0
 */
public interface FTAsyncBulkSaveTest extends FTWritableTestBase {

    /** Sub-path appended to {@link #getBasePath()} for body-driven bulk endpoints. */
    String BULK_SUB_PATH = "/bulk";

    /** Sub-path under which an asynchronous operation's job-status resource is exposed. */
    String ASYNC_JOB_PATH_MARKER = "/async/jobs/";

    /** Terminal lifecycle state the dispatched job reaches once the off-thread persist completes. */
    String SUCCEEDED_STATE = "SUCCEEDED";

    /** JSON fragment the job-status body carries once the operation has succeeded. */
    String SUCCEEDED_FRAGMENT = "\"status\":\"" + SUCCEEDED_STATE + "\"";

    /** Bound on how long the dispatched job is polled before the assertion fails. */
    Duration ASYNC_JOB_TIMEOUT = Duration.ofSeconds(10);

    /**
     * Returns the JSON wire body for a fully valid bulk-save request — an
     * {@code {"items":[...]}} envelope whose elements are all valid input
     * DTOs.
     *
     * @return A JSON object literal in the bulk-request envelope shape.
     */
    String getValidBulkSaveBody();

    @Test
    @DisplayName("Should return 202 with a job Location when an async bulk save is accepted")
    default void shouldReturn202WithJobLocationWhenAsyncBulkSaveAccepted() {

        // Act
        final URI location = requestClient().post()
            .uri(getBasePath() + BULK_SUB_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidBulkSaveBody())
            .exchange()
            .expectStatus()
            .isAccepted()
            .returnResult(Void.class)
            .getResponseHeaders()
            .getLocation();

        // Assert
        if (location == null || !location.toString().contains(ASYNC_JOB_PATH_MARKER)) {

            throw new AssertionError("async bulk save must return a job Location under " + ASYNC_JOB_PATH_MARKER);
        }
    }

    @Test
    @DisplayName("Should drive the accepted async bulk save to a SUCCEEDED job on the managed executor")
    default void shouldReachSucceededJobStateWhenAsyncBulkSaveCompletes() {

        // Arrange — accept the async bulk save and capture its job-status Location.
        final URI location = requestClient().post()
            .uri(getBasePath() + BULK_SUB_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidBulkSaveBody())
            .exchange()
            .expectStatus()
            .isAccepted()
            .returnResult(Void.class)
            .getResponseHeaders()
            .getLocation();

        if (location == null) {

            throw new AssertionError("async bulk save must return a job Location");
        }

        // Act — the off-thread persist drives the job to its terminal SUCCEEDED state.
        final String jobLocation = location.toString();
        Awaitility.await()
            .atMost(ASYNC_JOB_TIMEOUT)
            .until(() -> jobStateBody(jobLocation).contains(SUCCEEDED_FRAGMENT));

        // Assert — the job reached SUCCEEDED, proving the dispatched persist committed.
        Assertions.assertTrue(jobStateBody(jobLocation).contains(SUCCEEDED_FRAGMENT),
            () -> "async bulk save job did not reach " + SUCCEEDED_STATE);
    }

    private String jobStateBody(final String jobLocation) {

        final byte[] body = requestClient().get()
            .uri(jobLocation)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult()
            .getResponseBody();

        if (body == null) {

            return "";
        }
        return new String(body, StandardCharsets.UTF_8).replace(" ", "");
    }
}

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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Functional test interface for an asynchronous save (POST) endpoint.
 *
 * <p>
 * An entity that flips its create to {@code @Async} answers {@code POST}
 * with {@code 202 Accepted} and a {@code Location} header pointing at a
 * job-status resource under {@code /async/jobs/}, rather than the synchronous
 * {@code 201 Created}. This suite asserts that accepted-and-dispatched
 * contract; the framework's own async-engine tests verify the job reaches a
 * terminal state.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class RolloutFT implements FTAsyncSaveTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/rollouts";
 *     }
 *
 *     @Override
 *     public String getValidInputJson() {
 *
 *         return "{\"label\":\"nightly\"}";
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
public interface FTAsyncSaveTest extends FTWritableTestBase {

    /** Sub-path under which an asynchronous operation's job-status resource is exposed. */
    String ASYNC_JOB_PATH_MARKER = "/async/jobs/";

    @Test
    @DisplayName("Should return 202 with a job Location when an async save is accepted")
    default void shouldReturn202WithJobLocationWhenAsyncSaveAccepted() {

        // Act
        final URI location = requestClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidInputJson())
            .exchange()
            .expectStatus()
            .isAccepted()
            .returnResult(Void.class)
            .getResponseHeaders()
            .getLocation();

        // Assert
        if (location == null || !location.toString().contains(ASYNC_JOB_PATH_MARKER)) {

            throw new AssertionError("async save must return a job Location under " + ASYNC_JOB_PATH_MARKER);
        }
    }
}

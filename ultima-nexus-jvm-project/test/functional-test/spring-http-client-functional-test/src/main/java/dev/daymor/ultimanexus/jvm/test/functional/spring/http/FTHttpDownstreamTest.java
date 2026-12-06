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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies an entity whose writes call a downstream service over HTTP: an
 * accepted write reaches the service, and a write the service refuses is
 * refused to the caller instead of reported as created.
 *
 * <p>
 * The suite runs the application's real HTTP client against an
 * {@link HttpDownstream}. It creates an entity and asserts the service
 * received exactly one {@code POST} on the entity's downstream path; then it
 * makes the service answer that path {@code 503}, and in turn reset the
 * connection, creates again each time, and asserts the caller gets a
 * {@code 502 Bad Gateway} problem body — the request was sound, the service it
 * depends on was not. A write whose downstream call failed must never pass
 * for a success, nor for a defect of the application itself.
 * </p>
 *
 * {@snippet :
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @Import({
 *     PostgresContainerTestConfig.class, HttpDownstreamTestConfig.class
 * })
 * class QuoteFT implements FTHttpDownstreamTest {
 *
 *     @Autowired
 *     private HttpDownstream downstream;
 *
 *     @Override
 *     public HttpDownstream getDownstream() {
 *
 *         return downstream;
 *     }
 *
 *     @Override
 *     public String getDownstreamPath() {
 *
 *         return "/quotes";
 *     }
 *
 *     // ... getBasePath(), getValidInputJson(), requestClient(), ...
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpDownstream
 * @since  0.9.0
 */
public interface FTHttpDownstreamTest extends FTTestBase {

    /** The method a create sends to the downstream service. */
    String CREATE_METHOD = "POST";

    /** The downstream calls one accepted create makes. */
    long CREATES_PER_WRITE = 1L;

    /** The status the downstream service refuses a write with. */
    int REFUSAL_STATUS = 503;

    /** The status a caller receives when the downstream service refused its write. */
    int BAD_GATEWAY_STATUS = HttpStatus.BAD_GATEWAY.value();

    /** JSON path of the status the problem body carries. */
    String PROBLEM_STATUS = "$.status";

    /**
     * Returns the downstream service the application's calls reach.
     *
     * @return the downstream service
     */
    HttpDownstream getDownstream();

    /**
     * Returns the path a create is sent to on the downstream service (e.g.
     * {@code "/quotes"}).
     *
     * @return the downstream path
     */
    String getDownstreamPath();

    /**
     * Returns a valid create body for the entity.
     *
     * @return the JSON create body
     */
    String getValidInputJson();

    /**
     * Restores the downstream service's default answer and clears what it
     * recorded, so no suite inherits another's stub.
     */
    @AfterEach
    default void resetDownstream() {

        getDownstream().reset();
    }

    /**
     * Asserts an accepted create reaches the downstream service once.
     */
    @Test
    @DisplayName("A create is sent to the downstream service once when the service accepts it")
    default void shouldSendCreateToDownstreamServiceWhenItAccepts() {

        getDownstream().reset();

        requestClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidInputJson())
            .exchange()
            .expectStatus()
            .is2xxSuccessful();

        final long calls = getDownstream().requestCount(CREATE_METHOD, getDownstreamPath());

        assertThat(calls).as("the downstream service received "
            + calls
            + " creates on "
            + getDownstreamPath()
            + " for one accepted write").isEqualTo(CREATES_PER_WRITE);
    }

    /**
     * Asserts a create the downstream service refuses is refused to the caller.
     */
    @Test
    @DisplayName("A create the downstream service refuses answers 502 Bad Gateway instead of success")
    default void shouldRefuseCreateWhenDownstreamServiceFails() {

        getDownstream().reset();
        getDownstream().refuseWith(CREATE_METHOD, getDownstreamPath(), REFUSAL_STATUS);

        assertCreateAnswersBadGateway();
    }

    /**
     * Asserts a create whose downstream call cannot even be completed is
     * refused to the caller.
     */
    @Test
    @DisplayName("A create whose downstream connection fails answers 502 Bad Gateway instead of success")
    default void shouldRefuseCreateWhenDownstreamConnectionFails() {

        getDownstream().reset();
        getDownstream().dropConnection(CREATE_METHOD, getDownstreamPath());

        assertCreateAnswersBadGateway();
    }

    private void assertCreateAnswersBadGateway() {

        requestClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidInputJson())
            .exchange()
            .expectStatus()
            .isEqualTo(BAD_GATEWAY_STATUS)
            .expectBody()
            .jsonPath(PROBLEM_STATUS)
            .isEqualTo(BAD_GATEWAY_STATUS);
    }
}

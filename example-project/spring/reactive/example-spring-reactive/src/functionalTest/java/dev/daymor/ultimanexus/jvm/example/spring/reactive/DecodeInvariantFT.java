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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

/**
 * Proves a domain invariant violated while the request body is decoded answers, on WebFlux, with the
 * {@code 422} and problem detail the blocking stack gives.
 *
 * <p>
 * The probe request type rejects a non-positive weight in its constructor with an
 * {@link IllegalArgumentException}. The reactive codec wraps that in its own decoding exception; unless the
 * handler searches the cause chain the caller reads a generic {@code 400} instead of the {@code 422} naming
 * the violated rule.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, DecodeInvariantFT.WeightProbeController.class
})
class DecodeInvariantFT {

    /** The probe path, mapped without the API prefix the WebFlux configurer prepends. */
    private static final String PROBE = "/api/weight-probe";

    /** The message the invariant raises. */
    private static final String INVARIANT = "weight must be positive";

    /** The request member under test. */
    private static final String WEIGHT = "weight";

    /** The roles every caller here holds. */
    private static final String USER = "USER";

    /** The administrator role. */
    private static final String ADMIN = "ADMIN";

    /** The status a violated invariant answers with. */
    private static final int UNPROCESSABLE = 422;

    /** A weight breaking the invariant. */
    private static final int REJECTED = -1;

    /** A weight holding the invariant. */
    private static final int ACCEPTED = 3;

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token the caller presents. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldAnswerUnprocessableEntityNamingTheViolatedInvariant() {

        AuthenticatedWebTestClients.boundTo(port, jwtTestFactory, USER, ADMIN)
            .post()
            .uri(PROBE)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(WEIGHT, REJECTED))
            .exchange()
            .expectStatus()
            .isEqualTo(UNPROCESSABLE)
            .expectBody()
            .jsonPath("$.status")
            .isEqualTo(UNPROCESSABLE)
            .jsonPath("$.title")
            .isEqualTo("domain_invariant")
            .jsonPath("$.detail")
            .isEqualTo(INVARIANT);
    }

    @Test
    void shouldAcceptWeightThatHoldsTheInvariant() {

        AuthenticatedWebTestClients.boundTo(port, jwtTestFactory, USER, ADMIN)
            .post()
            .uri(PROBE)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(WEIGHT, ACCEPTED))
            .exchange()
            .expectStatus()
            .isOk();
    }

    /**
     * The request body whose constructor enforces the invariant.
     *
     * @param weight the weight, which must be positive.
     */
    record Weight(int weight) {

        Weight {

            if (weight <= 0) {

                throw new IllegalArgumentException(INVARIANT);
            }
        }
    }

    /**
     * Echoes an accepted body, so a pass proves the decode went through.
     */
    @RestController
    static class WeightProbeController {

        @PostMapping("/weight-probe")
        Mono<Map<String, Integer>> accept(@RequestBody final Weight body) {

            return Mono.just(Map.of(WEIGHT, body.weight()));
        }
    }
}

/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.exception;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlocking;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.CallBlockingAdvice;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A route whose blocking bridge runs out of time answers {@code 504} with the problem body on the reactive stack.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CallBlockingWebFluxTest {

    /** A bound small enough to keep the test fast. */
    private static final Duration TINY = Duration.ofMillis(100);

    /** What the route waits for. */
    private static final String WHAT = "the slow dependency";

    /** The client bound to the slow route and the advice. */
    private final WebTestClient client
        = WebTestClient.bindToController(new SlowRoute()).controllerAdvice(new CallBlockingAdvice()).build();

    @Test
    void shouldAnswer504WithTheProblemWhenTheBridgeTimesOut() {

        final EntityExchangeResult<String> result = client.get()
            .uri("/slow")
            .accept(MediaType.APPLICATION_PROBLEM_JSON)
            .exchange()
            .expectBody(String.class)
            .returnResult();

        assertThat(result.getStatus() + result.getResponseBody()).startsWith(HttpStatus.GATEWAY_TIMEOUT.toString())
            .contains("\"code\":\"call_timeout\"")
            .contains("\"awaited\":\"" + WHAT + "\"")
            .contains("\"limitMillis\":100");
    }

    /** A route that blocks on a call that never completes. */
    @RestController
    static class SlowRoute {

        @GetMapping("/slow")
        Mono<String> slow() {

            return Mono.fromCallable(() -> CallBlocking.await(WHAT, Mono.<String>never(), TINY))
                .subscribeOn(Schedulers.boundedElastic());
        }
    }
}

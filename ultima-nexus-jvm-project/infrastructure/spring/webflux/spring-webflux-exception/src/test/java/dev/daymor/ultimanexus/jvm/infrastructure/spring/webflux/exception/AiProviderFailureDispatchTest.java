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

import java.time.Clock;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.AiRefusalAdvice;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ErrorResponseProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ProblemTypeResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ValidationProblemDetailFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A reactive route whose AI call fails because the provider is overloaded, rate limits or errors is answered by the
 * framework's advice with {@code 503}, {@code 429} or {@code 502} and a stable code, never with the generic
 * {@code 500 Unhandled failure answering a reactive request} and never with the provider's words.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AiProviderFailureDispatchTest {

    /** The neutral message. */
    private static final String FAILED = "completion failed";

    /** The overload status. */
    private static final int OVERLOADED = 503;

    /** A refused-request status. */
    private static final int REFUSED = 400;

    /** The provider's hint in seconds. */
    private static final int HINT = 17;

    /** The vendor's sentence, which must never reach the caller. */
    private static final String VENDOR = "ServerException: 503 . This model is currently experiencing high demand";

    /** The client bound to the routes and the framework advice, the catch-all included. */
    private final WebTestClient client = WebTestClient.bindToController(new Route())
        .controllerAdvice(new AiRefusalAdvice(Clock.systemUTC()),
            new ReactiveControllerExceptionHandler(
                new ValidationProblemDetailFactory(new ProblemTypeResolver(ErrorResponseProperties.DEFAULTS))))
        .build();

    @Test
    void shouldAnswer503WithRetryAfterWhenTheProviderIsOverloaded() {

        final EntityExchangeResult<String> result = get("/overloaded");

        assertThat(result.getStatus().value()).isEqualTo(OVERLOADED);
        assertThat(result.getResponseHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("30");
        assertThat(result.getResponseBody()).contains("\"code\":\"ai_provider_unavailable\"")
            .doesNotContain("high demand", "ServerException");
    }

    @Test
    void shouldAnswer429WithTheProvidersHintWhenTheProviderLimitsRequests() {

        final EntityExchangeResult<String> result = get("/limited");

        assertThat(result.getStatus().value()).isEqualTo(AiClientException.TOO_MANY_REQUESTS);
        assertThat(result.getResponseHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo(Integer.toString(HINT));
        assertThat(result.getResponseBody()).contains("\"code\":\"ai_rate_limited\"");
    }

    @Test
    void shouldAnswer502WhenTheProviderFailsInAnotherWay() {

        final EntityExchangeResult<String> result = get("/refused");

        assertThat(result.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(result.getResponseHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isNull();
        assertThat(result.getResponseBody()).contains("\"code\":\"ai_upstream_error\"");
    }

    private EntityExchangeResult<String> get(final String path) {

        return client.get()
            .uri(path)
            .accept(MediaType.APPLICATION_PROBLEM_JSON)
            .exchange()
            .expectBody(String.class)
            .returnResult();
    }

    /** Routes whose AI call fails, in the reactive way: the failure is the signal of the Mono. */
    @RestController
    static class Route {

        @GetMapping("/overloaded")
        Mono<String> overloaded() {

            return Mono.error(AiClientException.of(FAILED, OVERLOADED, null, new IllegalStateException(VENDOR)));
        }

        @GetMapping("/limited")
        Mono<String> limited() {

            return Mono.error(
                AiClientException.of(FAILED, AiClientException.TOO_MANY_REQUESTS, Duration.ofSeconds(HINT), null));
        }

        @GetMapping("/refused")
        Mono<String> refused() {

            return Mono.error(AiClientException.of(FAILED, REFUSED, null, new IllegalStateException(VENDOR)));
        }
    }
}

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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.exception;

import java.time.Clock;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.AiRefusalAdvice;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ErrorResponseProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ProblemTypeResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ValidationProblemDetailFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A route whose AI call fails because the provider is overloaded, rate limits or errors is answered by the
 * framework's advice on the servlet stack with {@code 503}, {@code 429} or {@code 502} and a stable code, never with
 * {@code 500} and never with the provider's words.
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

    /** The standalone MVC setup around the route and the framework advice, the catch-all included. */
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Route())
        .setControllerAdvice(new AiRefusalAdvice(Clock.systemUTC()),
            new ControllerExceptionHandler(
                new ValidationProblemDetailFactory(new ProblemTypeResolver(ErrorResponseProperties.DEFAULTS))))
        .build();

    @Test
    void shouldAnswer503WithRetryAfterWhenTheProviderIsOverloaded() throws Exception {

        final MockHttpServletResponse response
            = mvc.perform(MockMvcRequestBuilders.get("/overloaded").accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn()
                .getResponse();

        assertThat(response.getStatus()).isEqualTo(OVERLOADED);
        assertThat(response.getHeader(HttpHeaders.RETRY_AFTER)).isEqualTo("30");
        assertThat(response.getContentAsString()).contains("\"code\":\"ai_provider_unavailable\"")
            .doesNotContain("high demand", "ServerException");
    }

    @Test
    void shouldAnswer429WithTheProvidersHintWhenTheProviderLimitsRequests() throws Exception {

        final MockHttpServletResponse response
            = mvc.perform(MockMvcRequestBuilders.get("/limited").accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn()
                .getResponse();

        assertThat(response.getStatus()).isEqualTo(AiClientException.TOO_MANY_REQUESTS);
        assertThat(response.getHeader(HttpHeaders.RETRY_AFTER)).isEqualTo(Integer.toString(HINT));
        assertThat(response.getContentAsString()).contains("\"code\":\"ai_rate_limited\"");
    }

    @Test
    void shouldAnswer502WhenTheProviderFailsInAnotherWay() throws Exception {

        final MockHttpServletResponse response
            = mvc.perform(MockMvcRequestBuilders.get("/refused").accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn()
                .getResponse();

        assertThat(response.getStatus()).isEqualTo(org.springframework.http.HttpStatus.BAD_GATEWAY.value());
        assertThat(response.getHeader(HttpHeaders.RETRY_AFTER)).isNull();
        assertThat(response.getContentAsString()).contains("\"code\":\"ai_upstream_error\"");
    }

    /** Routes whose AI call fails. */
    @RestController
    static class Route {

        @GetMapping("/overloaded")
        String overloaded() {

            throw AiClientException.of(FAILED, OVERLOADED, null, new IllegalStateException(VENDOR));
        }

        @GetMapping("/limited")
        String limited() {

            throw AiClientException.of(FAILED, AiClientException.TOO_MANY_REQUESTS, Duration.ofSeconds(HINT), null);
        }

        @GetMapping("/refused")
        String refused() {

            throw AiClientException.of(FAILED, REFUSED, null, new IllegalStateException(VENDOR));
        }
    }
}

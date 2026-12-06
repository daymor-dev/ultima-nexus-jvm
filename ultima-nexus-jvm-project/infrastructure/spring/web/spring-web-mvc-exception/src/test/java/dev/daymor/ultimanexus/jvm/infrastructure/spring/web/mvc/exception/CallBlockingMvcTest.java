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

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlocking;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.CallBlockingAdvice;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A route whose blocking bridge runs out of time answers {@code 504} with the problem body on the servlet stack.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CallBlockingMvcTest {

    /** A bound small enough to keep the test fast. */
    private static final Duration TINY = Duration.ofMillis(100);

    /** What the route waits for. */
    private static final String WHAT = "the slow dependency";

    /** The standalone MVC setup around the slow route. */
    private final MockMvc mvc
        = MockMvcBuilders.standaloneSetup(new SlowRoute()).setControllerAdvice(new CallBlockingAdvice()).build();

    @Test
    void shouldAnswer504WithTheProblemWhenTheBridgeTimesOut() throws Exception {

        final MockHttpServletResponse response
            = mvc.perform(MockMvcRequestBuilders.get("/slow").accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn()
                .getResponse();

        assertThat(response.getStatus() + response.getContentAsString()).startsWith("504")
            .contains("\"status\":504")
            .contains("\"code\":\"call_timeout\"")
            .contains("\"awaited\":\"" + WHAT + "\"")
            .contains("\"limitMillis\":100")
            .doesNotContain("ultima-nexus.call.timeout")
            .doesNotContain("at dev.daymor");
    }

    /** A route that blocks on a call that never completes. */
    @RestController
    static class SlowRoute {

        @GetMapping("/slow")
        String slow() {

            return CallBlocking.await(WHAT, Mono.<String>never(), TINY);
        }
    }
}

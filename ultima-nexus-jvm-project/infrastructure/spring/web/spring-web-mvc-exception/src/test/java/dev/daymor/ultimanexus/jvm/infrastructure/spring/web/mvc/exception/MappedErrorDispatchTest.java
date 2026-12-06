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

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.daymor.ultimanexus.jvm.application.exception.ErrorMapping;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ErrorResponseProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ProblemTypeResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ValidationProblemDetailFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A route that throws an exception carrying {@link ErrorMapping} is answered by the framework's own advice on the
 * servlet stack, with no handler of the application.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MappedErrorDispatchTest {

    /** The status of the mapping. */
    private static final int UNPROCESSABLE = 422;

    /** The standalone MVC setup around the route and the framework advice. */
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Route())
        .setControllerAdvice(new ControllerExceptionHandler(
            new ValidationProblemDetailFactory(new ProblemTypeResolver(ErrorResponseProperties.DEFAULTS))))
        .build();

    @Test
    void shouldAnswerTheMappedProblemWithoutAnApplicationHandler() throws Exception {

        final MockHttpServletResponse response
            = mvc.perform(MockMvcRequestBuilders.get("/tracks").accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn()
                .getResponse();

        assertThat(response.getStatus()).isEqualTo(UNPROCESSABLE);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getContentAsString()).contains("\"title\":\"no_matching_tracks\"")
            .contains("\"code\":\"no_matching_tracks\"")
            .contains("\"status\":422")
            .contains("\"detail\":\"No tracks matched.\"")
            .doesNotContain("jdbc");
    }

    /** The exception under test. */
    @ErrorMapping(status = UNPROCESSABLE, code = "no_matching_tracks", message = "No tracks matched.")
    static class NoMatch extends RuntimeException {

        private static final long serialVersionUID = 1L;

        NoMatch() {

            super("jdbc:postgresql://db-3/tracks refused");
        }
    }

    /** A route that throws it. */
    @RestController
    static class Route {

        @GetMapping("/tracks")
        String tracks() {

            throw new NoMatch();
        }
    }
}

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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlockingException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CallBlockingProblems}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CallBlockingProblemsTest {

    /** What the failure waited for. */
    private static final String WHAT = "the embedding";

    /** The limit that passed. */
    private static final Duration LIMIT = Duration.ofSeconds(30);

    /** The internal hint the exception message carries and the body must not. */
    private static final String INTERNAL = "ultima-nexus.call.timeout";

    private static CallBlockingException timeout() {

        return new CallBlockingException("Gave up waiting for the embedding. Raise " + INTERNAL, WHAT, LIMIT);
    }

    @Test
    void shouldAnswer504NamingWhatWasAwaitedAndTheLimit() {

        final ProblemDetail problem = CallBlockingProblems.timedOut(timeout());

        assertThat(problem).extracting(ProblemDetail::getStatus, ProblemDetail::getProperties, ProblemDetail::getDetail)
            .containsExactly(HttpStatus.GATEWAY_TIMEOUT.value(),
                Map.of("code", "call_timeout", "awaited", WHAT, "limitMillis", LIMIT.toMillis()),
                "Gave up waiting for the embedding: no answer within 30000ms.");
    }

    @Test
    void shouldLeaveTheInternalsOutOfTheBody() {

        final ProblemDetail problem = CallBlockingProblems.timedOut(timeout());

        assertThat(problem.getDetail() + problem.getTitle()).doesNotContain(INTERNAL).doesNotContain("Exception");
    }
}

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
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlockingException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CallBlockingAdvice}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CallBlockingAdviceTest {

    /** The limit that passed. */
    private static final Duration LIMIT = Duration.ofMillis(250);

    /** What the route waited for. */
    private static final String CHAT = "the chat call";

    @Test
    void shouldMapTheTimeoutToA504ProblemResponse() {

        final ResponseEntity<ProblemDetail> answer
            = new CallBlockingAdvice().timedOut(new CallBlockingException("m", CHAT, LIMIT));

        assertThat(answer).extracting(ResponseEntity::getStatusCode, entity -> entity.getBody().getProperties())
            .containsExactly(HttpStatus.GATEWAY_TIMEOUT,
                Map.of("code", "call_timeout", "awaited", CHAT, "limitMillis", LIMIT.toMillis()));
    }
}

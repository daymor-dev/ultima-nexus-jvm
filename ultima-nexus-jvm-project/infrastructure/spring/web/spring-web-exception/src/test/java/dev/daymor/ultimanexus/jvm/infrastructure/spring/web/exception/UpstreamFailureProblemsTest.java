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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientException;
import dev.daymor.ultimanexus.jvm.application.exception.SafeMessage;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link UpstreamFailureProblems}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class UpstreamFailureProblemsTest {

    /** The downstream detail that must never reach the caller. */
    private static final String DOWNSTREAM_DETAIL = "billing answered 500: stack trace at BillingService";

    @Test
    void shouldAnswerBadGatewayWhenCallFailed() {

        final ProblemDetail problem
            = UpstreamFailureProblems.classify(new HttpClientException(DOWNSTREAM_DETAIL)).orElseThrow();

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY.value());
    }

    @Test
    void shouldCarryOnlySafeWordingWhenCallFailed() {

        final ProblemDetail problem
            = UpstreamFailureProblems.classify(new HttpClientException(DOWNSTREAM_DETAIL)).orElseThrow();

        assertThat(problem.getDetail()).isEqualTo(SafeMessage.UPSTREAM_FAILURE);
    }

    @Test
    void shouldAnswerBadGatewayWhenCallFailureIsWrapped() {

        final RuntimeException wrapped = new IllegalStateException("proxy", new HttpClientException(DOWNSTREAM_DETAIL));

        assertThat(UpstreamFailureProblems.classify(wrapped)).isPresent();
    }

    @Test
    void shouldLeaveOtherFailuresUnclassified() {

        assertThat(UpstreamFailureProblems.classify(new IllegalStateException(DOWNSTREAM_DETAIL))).isEmpty();
    }
}

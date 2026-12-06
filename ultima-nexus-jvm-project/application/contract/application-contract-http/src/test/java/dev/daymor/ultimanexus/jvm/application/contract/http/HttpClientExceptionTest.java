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

package dev.daymor.ultimanexus.jvm.application.contract.http;

import java.io.IOException;
import java.io.UncheckedIOException;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link HttpClientException#isCauseOf(Throwable)}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HttpClientExceptionTest {

    /** The message every probe failure carries. */
    private static final String MESSAGE = "billing call failed";

    @Test
    void shouldRecogniseCallFailureWhenRaisedDirectly() {

        assertThat(HttpClientException.isCauseOf(new HttpClientException(MESSAGE))).isTrue();
    }

    @Test
    void shouldRecogniseCallFailureWhenWrappedDeeper() {

        final IOException transport = new IOException(new HttpClientException(MESSAGE));
        final RuntimeException wrapped = new IllegalStateException(MESSAGE, new UncheckedIOException(transport));

        assertThat(HttpClientException.isCauseOf(wrapped)).isTrue();
    }

    @Test
    void shouldRejectFailureWhenNoCallFailureIsInTheChain() {

        assertThat(HttpClientException.isCauseOf(new IllegalStateException(MESSAGE))).isFalse();
    }

    @Test
    void shouldStopWhenTheCauseChainIsCyclic() {

        final IllegalStateException first = new IllegalStateException(MESSAGE);
        final IllegalArgumentException second = new IllegalArgumentException(MESSAGE, first);
        first.initCause(second);

        assertThat(HttpClientException.isCauseOf(first)).isFalse();
    }
}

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

package dev.daymor.ultimanexus.jvm.application.exception;

import java.net.HttpURLConnection;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves {@link ErrorKind#ofStatus(int)} groups HTTP error statuses into the families the transports translate.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ErrorKindTest {

    /** HTTP 422. */
    private static final int UNPROCESSABLE = 422;

    /** HTTP 429. */
    private static final int TOO_MANY_REQUESTS = 429;

    /** A client status with no family of its own. */
    private static final int TEAPOT = 418;

    /** The last server status. */
    private static final int LAST = 599;

    @Test
    void shouldGroupTheStatusesTheFrameworkAnswers() {

        assertThat(ErrorKind.ofStatus(HttpURLConnection.HTTP_UNAUTHORIZED)).isEqualTo(ErrorKind.UNAUTHENTICATED);
        assertThat(ErrorKind.ofStatus(HttpURLConnection.HTTP_FORBIDDEN)).isEqualTo(ErrorKind.FORBIDDEN);
        assertThat(ErrorKind.ofStatus(HttpURLConnection.HTTP_NOT_FOUND)).isEqualTo(ErrorKind.NOT_FOUND);
        assertThat(ErrorKind.ofStatus(HttpURLConnection.HTTP_CONFLICT)).isEqualTo(ErrorKind.CONFLICT);
        assertThat(ErrorKind.ofStatus(HttpURLConnection.HTTP_PRECON_FAILED)).isEqualTo(ErrorKind.CONFLICT);
        assertThat(ErrorKind.ofStatus(UNPROCESSABLE)).isEqualTo(ErrorKind.CONFLICT);
        assertThat(ErrorKind.ofStatus(TOO_MANY_REQUESTS)).isEqualTo(ErrorKind.RATE_LIMITED);
        assertThat(ErrorKind.ofStatus(HttpURLConnection.HTTP_CLIENT_TIMEOUT)).isEqualTo(ErrorKind.TIMEOUT);
        assertThat(ErrorKind.ofStatus(HttpURLConnection.HTTP_GATEWAY_TIMEOUT)).isEqualTo(ErrorKind.TIMEOUT);
        assertThat(ErrorKind.ofStatus(HttpURLConnection.HTTP_NOT_IMPLEMENTED)).isEqualTo(ErrorKind.NOT_IMPLEMENTED);
        assertThat(ErrorKind.ofStatus(HttpURLConnection.HTTP_UNAVAILABLE)).isEqualTo(ErrorKind.UNAVAILABLE);
    }

    @Test
    void shouldFallBackToInvalidForOtherClientStatusesAndInternalForOtherServerStatuses() {

        assertThat(ErrorKind.ofStatus(HttpURLConnection.HTTP_BAD_REQUEST)).isEqualTo(ErrorKind.INVALID);
        assertThat(ErrorKind.ofStatus(TEAPOT)).isEqualTo(ErrorKind.INVALID);
        assertThat(ErrorKind.ofStatus(HttpURLConnection.HTTP_INTERNAL_ERROR)).isEqualTo(ErrorKind.INTERNAL);
        assertThat(ErrorKind.ofStatus(LAST)).isEqualTo(ErrorKind.INTERNAL);
    }
}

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

package dev.daymor.ultimanexus.jvm.processor.common.openapi;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ResponseCode}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ResponseCodeTest {

    /** A valid {@code 200 OK} status code. */
    private static final int OK = 200;

    /** A valid {@code 204 No Content} status code. */
    private static final int NO_CONTENT = 204;

    /** A valid {@code 207 Multi-Status} status code. */
    private static final int MULTI_STATUS = 207;

    /** RFC 7232 {@code 304 Not Modified}. */
    private static final int NOT_MODIFIED = 304;

    /** A valid {@code 404 Not Found} status code. */
    private static final int NOT_FOUND = 404;

    /** An invalid HTTP status one below the RFC 9110 minimum. */
    private static final int BELOW_MIN_STATUS = 99;

    /** An invalid HTTP status one above the RFC 9110 maximum. */
    private static final int ABOVE_MAX_STATUS = 600;

    /** Shared phrase asserted on the out-of-range exception message. */
    private static final String OUT_OF_RANGE = "out of range";

    @Test
    void shouldRejectBlankDescription() {

        assertThatThrownBy(() -> new ResponseCode(OK, "  ", ResponseCode.SCHEMA_NONE))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("description");
    }

    @Test
    void shouldRejectStatusBelowMinimum() {

        assertThatThrownBy(() -> new ResponseCode(BELOW_MIN_STATUS, "x", ResponseCode.SCHEMA_NONE))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(OUT_OF_RANGE);
    }

    @Test
    void shouldRejectStatusAboveMaximum() {

        assertThatThrownBy(() -> new ResponseCode(ABOVE_MAX_STATUS, "x", ResponseCode.SCHEMA_NONE))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(OUT_OF_RANGE);
    }

    @Test
    void shouldMarkBodylessFactoryAsBodyless() {

        final ResponseCode code = ResponseCode.bodyless(NO_CONTENT, "no body");
        assertThat(code.isBodyless()).isTrue();
        assertThat(code.schemaName()).isEqualTo(ResponseCode.SCHEMA_NONE);
    }

    @Test
    void shouldBuildProblemDetailViaFactory() {

        final ResponseCode code = ResponseCode.problem(NOT_FOUND, "not found");
        assertThat(code.isBodyless()).isFalse();
        assertThat(code.schemaName()).isEqualTo(ResponseCode.SCHEMA_PROBLEM_DETAIL);
    }

    @Test
    void shouldBuildBulkResultViaFactory() {

        final ResponseCode code = ResponseCode.bulkResult(MULTI_STATUS, "envelope");
        assertThat(code.isBodyless()).isFalse();
        assertThat(code.schemaName()).isEqualTo(ResponseCode.SCHEMA_BULK_RESULT);
    }

    @Test
    void shouldBuildNotModifiedAsBodylessResponse() {

        final ResponseCode code = ResponseCode.notModified();
        assertThat(code.status()).isEqualTo(NOT_MODIFIED);
        assertThat(code.isBodyless()).isTrue();
        assertThat(code.schemaName()).isEqualTo(ResponseCode.SCHEMA_NONE);
    }
}

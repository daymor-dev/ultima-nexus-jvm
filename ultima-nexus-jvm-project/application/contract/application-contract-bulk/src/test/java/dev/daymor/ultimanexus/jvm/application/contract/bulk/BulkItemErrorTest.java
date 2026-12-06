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

package dev.daymor.ultimanexus.jvm.application.contract.bulk;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link BulkItemError} factory methods and
 * canonical-constructor validation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkItemErrorTest {

    /** Sample problem-type URI used across these tests. */
    private static final String TYPE = "https://ultima-nexus.dev/problems/validation";

    /** Sample problem title used across these tests. */
    private static final String TITLE = "Validation failed";

    /** Sample problem detail used across these tests. */
    private static final String DETAIL = "name must not be blank";

    /** Sample minimal-error title used across these tests. */
    private static final String CONFLICT_TITLE = "Optimistic-lock conflict";

    /** Substring of the out-of-range status validation message. */
    private static final String STATUS_RANGE_MESSAGE = "4xx or 5xx";

    /** A valid 4xx HTTP status code. */
    private static final int BAD_REQUEST = 400;

    /** A valid 4xx HTTP status code. */
    private static final int CONFLICT = 409;

    /** An invalid status code below the 4xx floor. */
    private static final int OK = 200;

    /** An invalid status code above the 5xx ceiling. */
    private static final int OUT_OF_RANGE_HIGH = 600;

    @Test
    void shouldBuildFullySpecifiedError() {

        final BulkItemError error = BulkItemError.of(TYPE, TITLE, BAD_REQUEST, DETAIL);

        assertThat(error.type()).isEqualTo(TYPE);
        assertThat(error.title()).isEqualTo(TITLE);
        assertThat(error.status()).isEqualTo(BAD_REQUEST);
        assertThat(error.detail()).isEqualTo(DETAIL);
    }

    @Test
    void shouldBuildMinimalErrorWithNullTypeAndDetail() {

        final BulkItemError error = BulkItemError.of(CONFLICT, CONFLICT_TITLE);

        assertThat(error.type()).isNull();
        assertThat(error.title()).isEqualTo(CONFLICT_TITLE);
        assertThat(error.status()).isEqualTo(CONFLICT);
        assertThat(error.detail()).isNull();
    }

    @Test
    void shouldRejectNullTitle() {

        assertThatNullPointerException().isThrownBy(() -> new BulkItemError(TYPE, null, BAD_REQUEST, DETAIL))
            .withMessageContaining("title");
    }

    @Test
    void shouldRejectStatusBelowFourHundred() {

        assertThatThrownBy(() -> BulkItemError.of(OK, TITLE)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(STATUS_RANGE_MESSAGE);
    }

    @Test
    void shouldRejectStatusAboveFiveNinetyNine() {

        assertThatThrownBy(() -> BulkItemError.of(OUT_OF_RANGE_HIGH, TITLE))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(STATUS_RANGE_MESSAGE);
    }
}

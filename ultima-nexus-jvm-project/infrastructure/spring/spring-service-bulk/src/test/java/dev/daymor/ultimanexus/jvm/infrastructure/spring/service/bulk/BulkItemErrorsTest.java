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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk;

import java.net.HttpURLConnection;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemError;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

class BulkItemErrorsTest {

    /** Reusable invalid-input message. */
    private static final String BAD_INPUT_MESSAGE = "bad input";

    /** Reusable unclassified-failure message. */
    private static final String BOOM = "boom";

    @Test
    void shouldMapNotFoundExceptionTo404() {

        final BulkItemError error
            = BulkItemErrors.from(new NotFoundException(TestIdentifiable.class, UUID.randomUUID()));

        assertThat(error.status()).isEqualTo(HttpURLConnection.HTTP_NOT_FOUND);
        assertThat(error.title()).isNotBlank();
    }

    @Test
    void shouldMapInvalidInputExceptionTo400() {

        final BulkItemError error = BulkItemErrors.from(new InvalidInputException(BAD_INPUT_MESSAGE));

        assertThat(error.status()).isEqualTo(HttpURLConnection.HTTP_BAD_REQUEST);
        assertThat(error.title()).isEqualTo(BAD_INPUT_MESSAGE);
    }

    @Test
    void shouldMapPreconditionFailedExceptionTo412() {

        final BulkItemError error = BulkItemErrors.from(new PreconditionFailedException("stale"));

        assertThat(error.status()).isEqualTo(HttpURLConnection.HTTP_PRECON_FAILED);
    }

    @Test
    void shouldMapUnknownExceptionTo500WithDetail() {

        final BulkItemError error = BulkItemErrors.from(new IllegalStateException(BOOM));

        assertThat(error.status()).isEqualTo(HttpURLConnection.HTTP_INTERNAL_ERROR);
        assertThat(error.detail()).isEqualTo(BOOM);
        assertThat(error.title()).isEqualTo("Item processing failed");
    }
}

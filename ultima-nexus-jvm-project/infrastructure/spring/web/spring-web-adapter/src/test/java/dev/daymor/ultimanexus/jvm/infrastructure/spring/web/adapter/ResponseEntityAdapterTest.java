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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter;

import java.net.URI;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.adapter.AdaptableResult;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ResponseEntityAdapter} building of
 * {@link ResponseEntity} instances from {@link AdaptableResult}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ResponseEntityAdapterTest {

    /** Test body value. */
    private static final String BODY = "test-body";

    /** Custom header value used in tests. */
    private static final String HEADER_VALUE = "value";

    /** Custom header name used in tests. */
    private static final String CUSTOM_HEADER = "X-Custom";

    /** Custom response prefix used in tests. */
    private static final String CUSTOM_PREFIX = "custom-";

    @Nested
    class OkTests {

        @Test
        void shouldReturnOkResponseWhenAdapted() {

            // Arrange
            final ResponseEntityAdapter<String> adapter = ResponseEntityAdapter.ok();

            // Act
            final AdaptableResult<ResponseEntity<?>, ResponseEntity<?>> result = adapter.adapt(BODY);

            // Assert
            final ResponseEntity<?> response = result.fold(r -> r, r -> r);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isEqualTo(BODY);
        }
    }

    @Nested
    class NoContentTests {

        @Test
        void shouldReturnNoContentResponseWhenAdapted() {

            // Arrange
            final ResponseEntityAdapter<String> adapter = ResponseEntityAdapter.noContent();

            // Act
            final AdaptableResult<ResponseEntity<?>, ResponseEntity<?>> result = adapter.adapt(BODY);

            // Assert
            final ResponseEntity<?> response = result.fold(r -> r, r -> r);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(response.getBody()).isNull();
        }
    }

    @Nested
    class CreatedTests {

        @Test
        void shouldReturnCreatedResponseWithLocationWhenAdapted() {

            // Arrange
            final URI location = URI.create("/items/1");
            final ResponseEntityAdapter<String> adapter = ResponseEntityAdapter.created(body -> location);

            // Act
            final AdaptableResult<ResponseEntity<?>, ResponseEntity<?>> result = adapter.adapt(BODY);

            // Assert
            final ResponseEntity<?> response = result.fold(r -> r, r -> r);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(response.getHeaders().getLocation()).isEqualTo(location);
            assertThat(response.getBody()).isEqualTo(BODY);
        }
    }

    @Nested
    class NotFoundTests {

        @Test
        void shouldReturnNotFoundResponseWhenAdapted() {

            // Arrange
            final ResponseEntityAdapter<String> adapter = ResponseEntityAdapter.notFound();

            // Act
            final AdaptableResult<ResponseEntity<?>, ResponseEntity<?>> result = adapter.adapt(BODY);

            // Assert
            final ResponseEntity<?> response = result.fold(r -> r, r -> r);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }
    }

    @Nested
    class BadRequestTests {

        @Test
        void shouldReturnBadRequestResponseWhenAdapted() {

            // Arrange
            final ResponseEntityAdapter<String> adapter = ResponseEntityAdapter.badRequest();

            // Act
            final AdaptableResult<ResponseEntity<?>, ResponseEntity<?>> result = adapter.adapt(BODY);

            // Assert
            final ResponseEntity<?> response = result.fold(r -> r, r -> r);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }
    }

    @Nested
    class WithStatusTests {

        @Test
        void shouldReturnCustomStatusResponseWhenAdapted() {

            // Arrange
            final ResponseEntityAdapter<String> adapter = ResponseEntityAdapter.withStatus(HttpStatus.ACCEPTED);

            // Act
            final AdaptableResult<ResponseEntity<?>, ResponseEntity<?>> result = adapter.adapt(BODY);

            // Assert
            final ResponseEntity<?> response = result.fold(r -> r, r -> r);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
            assertThat(response.getBody()).isEqualTo(BODY);
        }
    }

    @Nested
    class WithHeadersTests {

        @Test
        void shouldReturnResponseWithHeadersWhenAdapted() {

            // Arrange
            final HttpHeaders headers = new HttpHeaders();
            headers.add(CUSTOM_HEADER, HEADER_VALUE);
            final ResponseEntityAdapter<String> adapter = ResponseEntityAdapter.withHeaders(HttpStatus.OK, headers);

            // Act
            final AdaptableResult<ResponseEntity<?>, ResponseEntity<?>> result = adapter.adapt(BODY);

            // Assert
            final ResponseEntity<?> response = result.fold(r -> r, r -> r);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getHeaders().getFirst(CUSTOM_HEADER)).isEqualTo(HEADER_VALUE);
            assertThat(response.getBody()).isEqualTo(BODY);
        }
    }

    @Nested
    class EmptyTests {

        @Test
        void shouldReturnEmptyResponseWithStatusWhenAdapted() {

            // Arrange
            final ResponseEntityAdapter<String> adapter = ResponseEntityAdapter.empty(HttpStatus.ACCEPTED);

            // Act
            final AdaptableResult<ResponseEntity<?>, ResponseEntity<?>> result = adapter.adapt(BODY);

            // Assert
            final ResponseEntity<?> response = result.fold(r -> r, r -> r);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
            assertThat(response.getBody()).isNull();
        }
    }

    @Nested
    class FromTests {

        @Test
        void shouldReturnCustomResponseWhenFromUsed() {

            // Arrange
            final ResponseEntityAdapter<String> adapter
                = ResponseEntityAdapter.from(body -> ResponseEntity.ok(CUSTOM_PREFIX + body));

            // Act
            final AdaptableResult<ResponseEntity<?>, ResponseEntity<?>> result = adapter.adapt(BODY);

            // Assert
            final ResponseEntity<?> response = result.fold(r -> r, r -> r);
            assertThat(response.getBody()).isEqualTo(CUSTOM_PREFIX + BODY);
        }
    }
}

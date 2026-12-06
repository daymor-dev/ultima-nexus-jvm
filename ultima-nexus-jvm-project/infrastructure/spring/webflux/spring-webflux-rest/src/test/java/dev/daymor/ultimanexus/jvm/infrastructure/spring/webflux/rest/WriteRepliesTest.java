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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link WriteReplies}: every reply to a state-changing request forbids storing, so a shared cache
 * that holds a cached read of the same URL never keeps the write's own reply.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WriteRepliesTest {

    /** The body every reply carries. */
    private static final String BODY = "body";

    /** The directive every write reply carries. */
    private static final String NO_STORE = "no-store";

    @Test
    void shouldForbidStoringTheCreatedReply() {

        final ResponseEntity<String> reply = WriteReplies.created(BODY);

        assertThat(reply.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(reply.getBody()).isEqualTo(BODY);
        assertThat(reply.getHeaders().getCacheControl()).isEqualTo(NO_STORE);
    }

    @Test
    void shouldForbidStoringTheOkReply() {

        final ResponseEntity<String> reply = WriteReplies.ok(BODY);

        assertThat(reply.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reply.getHeaders().getCacheControl()).isEqualTo(NO_STORE);
    }

    @Test
    void shouldForbidStoringTheNoContentReply() {

        final ResponseEntity<Void> reply = WriteReplies.noContent();

        assertThat(reply.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(reply.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL)).isEqualTo(NO_STORE);
    }
}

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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reads what the generated list and count endpoints answer, and makes texts
 * unique to one test run, for the suites that prove row ownership over HTTP.
 *
 * {@snippet :
 *
 * List<String> texts = OwnershipFtHttp.textsOf(client.get().uri("/api/reminder-steps"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class OwnershipFtHttp {

    /** How many characters of a random UUID make a text unique to one test run. */
    private static final int UNIQUE_LENGTH = 8;

    /** Types a JSON array of strings. */
    private static final ParameterizedTypeReference<List<String>> STRINGS = new ParameterizedTypeReference<>() {

    };

    private OwnershipFtHttp() {

        // Not instantiable
    }

    /**
     * Reads the texts of a page of rows.
     *
     * @param  request the request for the page.
     * @return         the {@code text} of every row it holds.
     */
    static List<String> textsOf(final RestTestClient.RequestHeadersSpec<?> request) {

        final List<String> texts = new ArrayList<>();

        request.exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.content[*].text")
            .value(STRINGS, texts::addAll);
        return texts;
    }

    /**
     * Reads the number a count endpoint answers.
     *
     * @param  request the request for the count.
     * @return         the count.
     */
    static long countOf(final RestTestClient.RequestHeadersSpec<?> request) {

        final String body
            = request.exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();

        assertThat(body).as("a count answers a number").isNotNull();

        return Long.parseLong(body.trim());
    }

    /**
     * Makes a text unique to one test run.
     *
     * @param  stem the readable part.
     * @return      the stem with a random suffix.
     */
    static String unique(final String stem) {

        return stem + UUID.randomUUID().toString().substring(0, UNIQUE_LENGTH);
    }
}

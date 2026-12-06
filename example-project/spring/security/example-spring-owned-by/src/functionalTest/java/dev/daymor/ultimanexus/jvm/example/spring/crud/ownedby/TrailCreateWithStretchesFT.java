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
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves a trail created together with its stretches on jOOQ: the stretches are
 * stored through their own service under the trail just stored, in the order
 * sent, and listed back in that order.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=true")
@ActiveProfiles("test")
class TrailCreateWithStretchesFT {

    /** The role that writes trails and stretches. */
    private static final String USER = "USER";

    /** The subject of every caller. */
    private static final String SUBJECT = "trail-caller";

    /** The trails' collection. */
    private static final String TRAILS = "/api/trails";

    /** The request creating a trail with its stretches. */
    private static final String WITH_STRETCHES = TRAILS + "/with-stretches";

    /** How many characters of a random UUID make a name unique to one test run. */
    private static final int UNIQUE_LENGTH = 8;

    /** The members of the request naming the trail and three stretches. */
    private static final String BODY_PATTERN = "{\"trail\":{\"name\":\"%s\"},"
        + "\"stretches\":[{\"label\":\"Zulu\"},{\"label\":\"Mike\"},{\"label\":\"Alpha\"}]}";

    /** Types a JSON array of strings. */
    private static final ParameterizedTypeReference<List<String>> STRINGS = new ParameterizedTypeReference<>() {

    };

    /** Types a JSON array of integers. */
    private static final ParameterizedTypeReference<List<Integer>> INTEGERS = new ParameterizedTypeReference<>() {

    };

    /** Types a JSON object body. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldStoreTheTrailWithItsStretchesAndListThemInTheOrderSent() {

        final Map<String,
            Object> created = caller().post()
                .uri(WITH_STRETCHES)
                .contentType(MediaType.APPLICATION_JSON)
                .body(BODY_PATTERN.formatted(unique("Ridge")))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).isNotNull();
        final String trail = String.valueOf(((Map<?, ?>) created.get("trail")).get("id"));

        assertThat(listed(trail, "label", STRINGS)).containsExactly("Zulu", "Mike", "Alpha");
        assertThat(listed(trail, "position", INTEGERS)).containsExactly(0, 1, 2);
    }

    @Test
    void shouldStoreNothingWhenOneStretchIsInvalid() {

        final String name = unique("Refused");

        caller().post()
            .uri(WITH_STRETCHES)
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"trail\":{\"name\":\"" + name + "\"},\"stretches\":[{\"label\":\"Fine\"},{}]}")
            .exchange()
            .expectStatus()
            .isBadRequest();

        final List<String> names = new ArrayList<>();

        caller().get()
            .uri(TRAILS + "?size=1000")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.content[*].name")
            .value(STRINGS, names::addAll);
        assertThat(names).doesNotContain(name);
    }

    private <T> List<T> listed(final String trail, final String field, final ParameterizedTypeReference<List<T>> type) {

        final List<T> values = new ArrayList<>();

        caller().get()
            .uri(TRAILS + '/' + trail + "/stretches")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.content[*]." + field)
            .value(type, values::addAll);
        return values;
    }

    private RestTestClient caller() {

        return client.mutate()
            .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + jwtTestFactory.mintForSubject(SUBJECT, USER))
            .build();
    }

    private static String unique(final String stem) {

        return stem + UUID.randomUUID().toString().substring(0, UNIQUE_LENGTH);
    }
}

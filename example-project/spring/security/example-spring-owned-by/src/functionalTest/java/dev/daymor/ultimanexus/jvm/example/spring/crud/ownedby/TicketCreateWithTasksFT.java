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
 * Proves that a ticket created together with its tasks needs the write roles of
 * the tasks as well as those of the ticket: a caller allowed to write tickets
 * but not tasks is refused and nothing is stored, and a task breaking the task
 * {@code @PreAuth(save)} expression refuses the whole request.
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
class TicketCreateWithTasksFT {

    /** The role that writes tickets. */
    private static final String USER = "USER";

    /** The role that writes tasks. */
    private static final String TASK_WRITER = "TASK_WRITER";

    /** The subject of every caller. */
    private static final String SUBJECT = "ticket-caller";

    /** The tickets' collection. */
    private static final String TICKETS = "/api/tickets";

    /** The request creating a ticket with its tasks. */
    private static final String WITH_TASKS = TICKETS + "/with-tasks";

    /** The tasks' collection. */
    private static final String TASKS = "/api/ticket-tasks";

    /** The title member of a ticket. */
    private static final String TITLE = "title";

    /** The text member of a task. */
    private static final String TEXT = "text";

    /** The suffix of a title or text that must never be stored. */
    private static final String REFUSED = "Refused";

    /** The page size. */
    private static final String SIZE = "?size=1000";

    /** The members of the request naming the ticket and its tasks. */
    private static final String BODY_PATTERN = "{\"ticket\":{\"title\":\"%s\"},\"tasks\":[{\"text\":\"%s\"}]}";

    /** How many characters of a random UUID make a title unique to one test run. */
    private static final int UNIQUE_LENGTH = 8;

    /** Types a JSON array of strings. */
    private static final ParameterizedTypeReference<List<String>> STRINGS = new ParameterizedTypeReference<>() {

    };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldStoreTheTicketWithItsTasksWhenTheCallerMayWriteBoth() {

        final String title = unique("Both");
        final String text = unique("Task");

        clientWith(USER, TASK_WRITER).post()
            .uri(WITH_TASKS)
            .contentType(MediaType.APPLICATION_JSON)
            .body(BODY_PATTERN.formatted(title, text))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody()
            .jsonPath("$.ticket.title")
            .isEqualTo(title)
            .jsonPath("$.tasks[0].text")
            .isEqualTo(text);

        assertThat(listed(clientWith(USER), TICKETS, TITLE)).contains(title);
        assertThat(listed(clientWith(USER), TASKS, TEXT)).contains(text);
    }

    @Test
    void shouldRefuseAndStoreNothingWhenTheCallerMayWriteTheTicketButNotItsTasks() {

        final String title = unique("TicketOnly");
        final String text = unique(REFUSED);

        clientWith(USER).post()
            .uri(WITH_TASKS)
            .contentType(MediaType.APPLICATION_JSON)
            .body(BODY_PATTERN.formatted(title, text))
            .exchange()
            .expectStatus()
            .isForbidden();

        assertThat(listed(clientWith(USER), TICKETS, TITLE)).doesNotContain(title);
        assertThat(listed(clientWith(USER), TASKS, TEXT)).doesNotContain(text);
    }

    @Test
    void shouldRefuseWhenTheCallerMayWriteTheTasksButNotTheTicket() {

        final String title = unique("TasksOnly");
        final String text = unique(REFUSED);

        clientWith(TASK_WRITER).post()
            .uri(WITH_TASKS)
            .contentType(MediaType.APPLICATION_JSON)
            .body(BODY_PATTERN.formatted(title, text))
            .exchange()
            .expectStatus()
            .isForbidden();

        assertThat(listed(clientWith(USER), TASKS, TEXT)).doesNotContain(text);
    }

    @Test
    void shouldRefuseAndStoreNothingWhenAnyTaskBreaksTheTaskSaveExpression() {

        final String title = unique("SealedTicket");
        final String text = "Sealed" + unique(REFUSED);

        clientWith(USER, TASK_WRITER).post()
            .uri(WITH_TASKS)
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"ticket\":{\"title\":\"%s\"},\"tasks\":[{\"text\":\"fine\"},{\"text\":\"%s\"}]}".formatted(title,
                text))
            .exchange()
            .expectStatus()
            .isForbidden();

        assertThat(listed(clientWith(USER), TICKETS, TITLE)).doesNotContain(title);
        assertThat(listed(clientWith(USER), TASKS, TEXT)).doesNotContain(text);
    }

    private List<String> listed(final RestTestClient caller, final String path, final String field) {

        final List<String> values = new ArrayList<>();

        caller.get()
            .uri(path + SIZE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.content[*]." + field)
            .value(STRINGS, values::addAll);
        return values;
    }

    private RestTestClient clientWith(final String... roles) {

        return client.mutate()
            .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + jwtTestFactory.mintForSubject(SUBJECT, roles))
            .build();
    }

    private static String unique(final String stem) {

        return stem + UUID.randomUUID().toString().substring(0, UNIQUE_LENGTH);
    }
}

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
 * Proves that a reminder created together with its steps is one atomic write
 * owned by the caller: the steps are the caller's through the reminder, a step
 * refused for any reason leaves nothing behind, and a step cannot be placed
 * under another subject's reminder.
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
class ReminderCreateWithStepsFT {

    /** The role both callers hold, so only ownership can separate them. */
    private static final String USER = "USER";

    /** A step text sent after the one naming a position. */
    private static final String MIKE = "Mike";

    /** A step text sent last. */
    private static final String ALPHA = "Alpha";

    /** A step text sent first, with a position the framework overrides. */
    private static final String ZULU = "Zulu";

    /** The steps of a reminder, as a path segment. */
    private static final String STEPS_SEGMENT = "/reminder-steps";

    /** The first caller's subject. */
    private static final String ALICE = "steps-alice";

    /** The second caller's subject. */
    private static final String BOB = "steps-bob";

    /** The first step. */
    private static final String PACK = "Pack";

    /** The second step. */
    private static final String LOCK_UP = "Lock up";

    /** The third step. */
    private static final String LEAVE = "Leave";

    /** A hidden step. */
    private static final String HIDDEN = "Hidden";

    /** A first step. */
    private static final String FIRST = "First";

    /** A second step. */
    private static final String SECOND = "Second";

    /** Bob's step. */
    private static final String BOBS_STEP = "Bobs step";

    /** The page size. */
    private static final String SIZE = "?size=1000";

    /** The status of a semantically invalid request. */
    private static final int UNPROCESSABLE = 422;

    /** The reminders collection. */
    private static final String REMINDERS = "/api/reminders";

    /** The request creating a reminder with its steps. */
    private static final String WITH_STEPS = REMINDERS + "/with-steps";

    /** The steps' collection. */
    private static final String STEPS_PATH = "/api/reminder-steps";

    /** The members of the request naming the reminder and its steps. */
    private static final String BODY_PATTERN = "{\"reminder\":{\"title\":\"%s\"},\"steps\":[%s]}";

    /** How many characters of a random UUID make a title unique to one test run. */
    private static final int UNIQUE_LENGTH = 8;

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
    void shouldStoreTheReminderOwnedByTheCallerWithItsStepsInTheOrderSent() {

        final String title = unique("Trip");

        clientFor(ALICE).post()
            .uri(WITH_STEPS)
            .contentType(MediaType.APPLICATION_JSON)
            .body(BODY_PATTERN.formatted(title, steps(PACK, LOCK_UP, LEAVE)))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectHeader()
            .exists(HttpHeaders.LOCATION)
            .expectBody()
            .jsonPath("$.reminder.owner")
            .isEqualTo(ALICE)
            .jsonPath("$.steps[0].text")
            .isEqualTo(PACK)
            .jsonPath("$.steps[1].text")
            .isEqualTo(LOCK_UP)
            .jsonPath("$.steps[2].text")
            .isEqualTo(LEAVE)
            .jsonPath("$.steps[*].id")
            .isNotEmpty();

        assertThat(titlesOf(ALICE)).contains(title);
        assertThat(titlesOf(BOB)).doesNotContain(title);
    }

    @Test
    void shouldKeepTheStepsOfTheNewReminderFromAnotherSubject() {

        final String title = unique("Private");
        final String reminder = createAs(ALICE, BODY_PATTERN.formatted(title, steps(HIDDEN)));

        assertThat(stepTexts(ALICE, reminder)).containsExactly(HIDDEN);
        assertThat(stepTexts(BOB, reminder)).isEmpty();
    }

    @Test
    void shouldStoreNothingAndNameTheStepWhenOneStepIsInvalid() {

        final String title = unique("Refused");

        clientFor(ALICE).post()
            .uri(WITH_STEPS)
            .contentType(MediaType.APPLICATION_JSON)
            .body(BODY_PATTERN.formatted(title, steps(FIRST, SECOND) + ",{}"))
            .exchange()
            .expectStatus()
            .isBadRequest()
            .expectBody()
            .jsonPath("$.errors[*].field")
            .value(STRINGS, fields -> assertThat(fields).contains("steps[2].text"));

        assertThat(titlesOf(ALICE)).doesNotContain(title);
        assertThat(stepTextsListed(ALICE)).doesNotContain(FIRST, SECOND);
    }

    @Test
    void shouldRefuseStepNamingAnotherSubjectsReminderAndStoreNothing() {

        final String bobs = createAs(BOB, BODY_PATTERN.formatted(unique("Bobs"), steps(BOBS_STEP)));
        final String title = unique("Planted");
        final String planted = "{\"text\":\"Planted\",\"reminder\":{\"id\":\"%s\"}}".formatted(bobs);

        clientFor(ALICE).post()
            .uri(WITH_STEPS)
            .contentType(MediaType.APPLICATION_JSON)
            .body(BODY_PATTERN.formatted(title, steps("Fine") + ',' + planted))
            .exchange()
            .expectStatus()
            .isEqualTo(UNPROCESSABLE);

        assertThat(titlesOf(ALICE)).doesNotContain(title);
        assertThat(stepTexts(BOB, bobs)).containsExactly(BOBS_STEP);
    }

    @Test
    void shouldStoreEachStepWithItsIndexAndListThemInThatOrderWhenTheRemindersStepsAreOrdered() {

        final String title = unique("Ordered");
        final String body
            = BODY_PATTERN.formatted(title, "{\"text\":\"" + ZULU + "\",\"position\":7}," + steps(MIKE, ALPHA));

        final String reminder = createAs(ALICE, body);

        assertThat(stepTexts(ALICE, reminder)).containsExactly(ZULU, MIKE, ALPHA);
        assertThat(positions(ALICE, reminder)).containsExactly(0, 1, 2);
        assertThat(textsOf(ALICE, REMINDERS + '/' + reminder + STEPS_SEGMENT + "?sort=text,asc")).containsExactly(ALPHA,
            MIKE, ZULU);
    }

    @Test
    void shouldReturnTheStepsWithTheirIndexInTheResponse() {

        clientFor(ALICE).post()
            .uri(WITH_STEPS)
            .contentType(MediaType.APPLICATION_JSON)
            .body(BODY_PATTERN.formatted(unique("Indexed"), steps(PACK, LOCK_UP)))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody()
            .jsonPath("$.steps[0].position")
            .isEqualTo(0)
            .jsonPath("$.steps[1].position")
            .isEqualTo(1);
    }

    private List<Integer> positions(final String subject, final String reminder) {

        final List<Integer> positions = new ArrayList<>();

        clientFor(subject).get()
            .uri(REMINDERS + '/' + reminder + STEPS_SEGMENT)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.content[*].position")
            .value(INTEGERS, positions::addAll);
        return positions;
    }

    private String createAs(final String subject, final String body) {

        final Map<String,
            Object> created = clientFor(subject).post()
                .uri(WITH_STEPS)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).isNotNull();
        return String.valueOf(((Map<?, ?>) created.get("reminder")).get("id"));
    }

    private List<String> titlesOf(final String subject) {

        final List<String> titles = new ArrayList<>();

        clientFor(subject).get()
            .uri(REMINDERS + SIZE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.content[*].title")
            .value(STRINGS, titles::addAll);
        return titles;
    }

    private List<String> stepTexts(final String subject, final String reminder) {

        return textsOf(subject, REMINDERS + '/' + reminder + STEPS_SEGMENT);
    }

    private List<String> stepTextsListed(final String subject) {

        return textsOf(subject, STEPS_PATH + SIZE);
    }

    private List<String> textsOf(final String subject, final String uri) {

        final List<String> texts = new ArrayList<>();

        clientFor(subject).get()
            .uri(uri)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.content[*].text")
            .value(STRINGS, texts::addAll);
        return texts;
    }

    private RestTestClient clientFor(final String subject) {

        return client.mutate()
            .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + jwtTestFactory.mintForSubject(subject, USER))
            .build();
    }

    private static String steps(final String... texts) {

        final List<String> steps = new ArrayList<>();

        for (final String text: texts) {

            steps.add("{\"text\":\"%s\"}".formatted(text));
        }
        return String.join(",", steps);
    }

    private static String unique(final String stem) {

        return stem + UUID.randomUUID().toString().substring(0, UNIQUE_LENGTH);
    }
}

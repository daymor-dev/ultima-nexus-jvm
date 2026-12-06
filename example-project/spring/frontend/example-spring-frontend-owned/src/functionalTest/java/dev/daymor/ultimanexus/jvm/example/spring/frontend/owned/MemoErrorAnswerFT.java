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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.owned;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves one failure answers each caller in the form it reads, over HTTP against the running application.
 *
 * <p>
 * The REST controllers and the rendered pages share the application, and both have an advice that turns a
 * failure into an answer. The page advice is scoped to the rendered controllers; were it to reach a REST
 * controller, a client parsing a problem detail would receive an HTML page instead, and were it missing, a
 * person looking at the screen would receive the container's error page. Only the running application, with
 * both advices registered, can tell the two apart — so each case asks for the same unknown memo.
 * </p>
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
class MemoErrorAnswerFT {

    /** The role every caller holds. */
    private static final String USER = "USER";

    /** The caller's subject. */
    private static final String ALICE = "listener-alice";

    /** A memo identifier nothing was stored under. */
    private static final String UNKNOWN = UUID.randomUUID().toString();

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldAnswerRestCallerWithProblemDetailWhenTheMemoIsUnknown() {

        caller().get()
            .uri("/api/memos/" + UNKNOWN)
            .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON)
            .exchange()
            .expectStatus()
            .isNotFound()
            .expectHeader()
            .contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            .expectBody()
            .jsonPath("$.status")
            .isEqualTo(HttpStatus.NOT_FOUND.value());
    }

    @Test
    void shouldAnswerPageViewerWithRenderedPageWhenTheMemoIsUnknown() {

        final String page = caller().get()
            .uri("/ui/memos/form/" + UNKNOWN)
            .accept(MediaType.TEXT_HTML)
            .exchange()
            .expectStatus()
            .isNotFound()
            .expectHeader()
            .contentTypeCompatibleWith(MediaType.TEXT_HTML)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(page).as("the failure renders as a page, not as the container's error page")
            .isNotNull()
            .contains("<html")
            .doesNotContain("Exception")
            .doesNotContain("Whitelabel");
    }

    private RestTestClient caller() {

        return client.mutate()
            .defaultHeader("Authorization", "Bearer " + jwtTestFactory.mintForSubject(ALICE, USER))
            .build();
    }
}

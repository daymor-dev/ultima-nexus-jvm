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

package dev.daymor.ultimanexus.jvm.example.spring.crud.frontendgroup;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test proving a declared dashboard page renders its embedded
 * entity's persisted rows on the htmx backend.
 *
 * <p>
 * A {@code @GeneratePage} that names entities is a dashboard rather than a static
 * content page. Vaadin composes it from the entity's generated list-view
 * component; htmx has no component model, so its controller reads the rows and
 * renders them into the same response. Only driving the real server proves the
 * htmx page arrives complete — a generator test asserts emitted text, and a
 * compile proves only that the text type-checks.
 * </p>
 *
 * <p>
 * The generated page tests ({@code @GenerateTests} on the declaration) already
 * prove the title, the content blocks, one section per embedded entity and the
 * Vaadin rendering. What they cannot see is a row: they seed no embedded entity,
 * so this test stays hand-written to create one and assert it renders inside the
 * dashboard's own response.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
// The framework's filter chain is on by default and ends in anyRequest().authenticated().
// Nothing in this application is secured, so there is no rule for it to enforce and leaving it on
// answers a browser-shaped request 401 instead of the expected redirect.
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class DashboardPageFT {

    /** The htmx dashboard route. */
    private static final String DASHBOARD_PATH = "/ui/dashboard";

    /** The htmx route of the entity the dashboard embeds. */
    private static final String PORTAL_PATH = "/ui/portals";

    /** The portal name a row is created with and the dashboard must show. */
    private static final String PORTAL_NAME = "Customer portal";

    /** The section heading the dashboard renders above the embedded list. */
    private static final String SECTION_HEADING = "Portals";

    /** The web client driving the running server. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldRenderTheEmbeddedEntityRowsWhenTheHtmxDashboardIsRequested() {

        client.post()
            .uri(PORTAL_PATH)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body("name=" + PORTAL_NAME.replace(" ", "+"))
            .exchange()
            .expectStatus()
            .is3xxRedirection();

        final String page = body(DASHBOARD_PATH);

        // The row must be in the dashboard's own response: a page that only linked to the list, or
        // fetched it afterwards from the browser, would not carry it here.
        assertThat(page).as("the dashboard renders the embedded entity's rows in its own response")
            .contains(SECTION_HEADING)
            .contains(PORTAL_NAME)
            .contains(PORTAL_PATH);
    }

    private String body(final String path) {

        final byte[] bytes
            = client.get().uri(path).exchange().expectStatus().isOk().expectBody().returnResult().getResponseBody();

        assertThat(bytes).as("the page returns a body").isNotNull();
        return new String(bytes, StandardCharsets.UTF_8);
    }
}

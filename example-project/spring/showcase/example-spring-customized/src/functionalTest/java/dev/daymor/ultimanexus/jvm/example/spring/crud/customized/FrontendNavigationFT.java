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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import com.vaadin.flow.router.Menu;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.frontend.SupportTicketListView;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test for the slice-6 zero-config navigation surface: the default
 * landing index and the cross-view navigation both backends gain with no
 * hand-written menu.
 *
 * <p>
 * This test proves the navigation reaches the running app end to end. The htmx
 * index at {@code /ui} lists the generated htmx views as a landing page; a
 * generated htmx page carries the shared navigation bar linking every generated
 * htmx view; and a generated Vaadin list view carries the {@code @Menu} entry that
 * populates the navigation drawer. It is hand-written because the navigation is an
 * application-wide surface composed across entities, not a generated per-entity
 * artefact that {@code @GenerateTests} produces.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class FrontendNavigationFT {

    /** The htmx default index landing path. */
    private static final String INDEX_PATH = "/ui";

    /** A generated htmx entity list path used to assert the shared navigation bar. */
    private static final String HANDOVER_NOTES_HTMX_PATH = "/ui/handover-notes";

    /** The RestTestClient bound to the running application. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldServeDefaultIndexListingGeneratedHtmxViews() {

        final String body = getHtml(INDEX_PATH);

        assertThat(body).as("the default index lists the generated htmx views as links")
            .isNotNull()
            .contains("un-index")
            .contains(HANDOVER_NOTES_HTMX_PATH);
    }

    @Test
    void shouldRenderSharedNavigationBarOnGeneratedHtmxPage() {

        final String body = getHtml(HANDOVER_NOTES_HTMX_PATH);

        assertThat(body).as("the generated htmx page carries the shared navigation bar with cross-view links")
            .isNotNull()
            .contains("un-nav")
            .contains(INDEX_PATH + "/");
    }

    @Test
    void shouldCarryMenuEntryOnGeneratedVaadinListView() {

        final Menu menu = SupportTicketListView.class.getAnnotation(Menu.class);

        assertThat(menu).as("the generated Vaadin list view carries a @Menu entry for the navigation drawer")
            .isNotNull();
        assertThat(menu.title()).as("the menu title is the title-cased route").isEqualTo("Support Tickets");
    }

    private String getHtml(final String path) {

        return client.get()
            .uri(path)
            .accept(MediaType.TEXT_HTML)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    }
}

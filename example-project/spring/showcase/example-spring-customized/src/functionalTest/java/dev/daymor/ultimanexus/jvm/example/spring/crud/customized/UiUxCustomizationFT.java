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

import com.vaadin.flow.router.Route;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.frontend.CustomNotesView;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.frontend.DeliveryNoteListView;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test for the slice-4 UI/UX customization surface: runtime theme
 * application, the shared htmx layout, and the hand-written-page escape hatch.
 *
 * <p>
 * This test proves the UI/UX layer reaches the running app end to end. The htmx
 * theme endpoint serves the configuration-resolved tokens and color scheme with
 * cache headers; the generated htmx list page decorates the shared layout and links
 * both the theme and the structural stylesheet; and a hand-written
 * {@code @Route("delivery-notes")} view wins over the generated one, which carries
 * {@code registerAtStartup = false}. It is hand-written because the customization
 * surface is application configuration and hand-authored overrides, not a generated
 * per-entity artefact.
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
class UiUxCustomizationFT {

    /** The path the framework serves the resolved theme stylesheet from. */
    private static final String THEME_CSS_PATH = "/ultima-nexus-frontend/theme.css";

    /** The htmx list route for the DeliveryNote entity. */
    private static final String DELIVERY_NOTES_HTMX_PATH = "/ui/delivery-notes";

    /** The overridden primary-color token configured in the test profile. */
    private static final String OVERRIDDEN_PRIMARY = "#0057b8";

    /** The route the generated and hand-written deliveryNotes views both target. */
    private static final String DELIVERY_NOTES_ROUTE = "delivery-notes";

    /** The RestTestClient bound to the running application. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldServeConfiguredThemeTokensAndSchemeWithCacheHeaders() {

        client.get()
            .uri(THEME_CSS_PATH)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .exists("ETag")
            .expectHeader()
            .valueMatches("Cache-Control", ".*max-age.*")
            .expectBody(String.class)
            .value(css -> assertThat(css).as("the served theme carries the configured token and scheme")
                .contains("--un-color-primary: " + OVERRIDDEN_PRIMARY)
                .contains("color-scheme: dark;"));
    }

    @Test
    void shouldDecorateSharedLayoutLinkingThemeAndStructureStylesheets() {

        final String body = client.get()
            .uri(DELIVERY_NOTES_HTMX_PATH)
            .accept(MediaType.TEXT_HTML)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(body).as("the generated htmx page decorates the shared layout")
            .isNotNull()
            .contains(THEME_CSS_PATH)
            .contains("/ultima-nexus-frontend/structure.css")
            .contains("un-header")
            .contains("un-table");
    }

    @Test
    void shouldDeferGeneratedRouteToHandWrittenViewOnSamePath() {

        final Route generated = DeliveryNoteListView.class.getAnnotation(Route.class);
        final Route handWritten = CustomNotesView.class.getAnnotation(Route.class);

        assertThat(generated).as("the generated list view carries a @Route").isNotNull();
        assertThat(generated.value()).as("the generated and hand-written views target the same path")
            .isEqualTo(DELIVERY_NOTES_ROUTE);
        assertThat(generated.registerAtStartup())
            .as("the generated view defers registration so a hand-written view can win")
            .isFalse();
        assertThat(handWritten).as("the hand-written view claims the deliveryNotes route").isNotNull();
        assertThat(handWritten.value()).isEqualTo(DELIVERY_NOTES_ROUTE);
        assertThat(handWritten.registerAtStartup()).as("the hand-written view registers at startup and therefore wins")
            .isTrue();
    }
}

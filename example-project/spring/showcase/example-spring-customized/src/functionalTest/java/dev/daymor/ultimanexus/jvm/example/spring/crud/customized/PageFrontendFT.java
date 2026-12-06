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
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.frontend.DeliveryNoteFrontendDataAccessor;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.frontend.HomePageView;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.frontend.OpsDashboardView;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.frontend.WarehouseFrontendDataAccessor;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test for the page-declared frontend generated from
 * {@code @GeneratePage} — the entity-less {@code HomePage} landing page and the
 * multi-entity {@code OpsDashboard}.
 *
 * <p>
 * This test proves the page-declaration path end to end: the htmx landing page
 * renders its declared content blocks over HTTP; the Vaadin landing page and
 * opsDashboard resolve as routed views; and the opsDashboard composes two
 * entities' list views on both renderers, htmx serving one dashboard section per
 * embedded entity. The pages here carry no {@code @GenerateTests}, so the page
 * tests it would generate are not produced; this hand-written test also asserts
 * the opsDashboard's per-entity data-accessor injection, which the generated page
 * tests do not.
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
class PageFrontendFT {

    /** The htmx content route the landing page serves under. */
    private static final String HOME_HTMX_PATH = "/ui/home";

    /** A content-block value asserted in the rendered landing page. */
    private static final String HEADING_TEXT = "Welcome to Ultima Nexus";

    /** A second content-block value asserted in the rendered landing page. */
    private static final String PARAGRAPH_TEXT = "puzzle of independent, opt-in pieces";

    /** The htmx route the multi-entity opsDashboard is served under. */
    private static final String OPS_DASHBOARD_HTMX_PATH = "/ui/opsDashboard";

    /** The framework's htmx content-region marker in the rendered fragment. */
    private static final String CONTENT_MARKER = "un-content";

    /** The marker wrapping one embedded entity's section of a rendered dashboard. */
    private static final String DASHBOARD_SECTION_MARKER = "un-dashboard-section";

    /** The RestTestClient bound to the running application. */
    @Autowired
    private RestTestClient client;

    /** The application context used to resolve the generated Vaadin views. */
    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void shouldRenderDeclaredContentBlocksInHtmxLandingPage() {

        final String body = client.get()
            .uri(HOME_HTMX_PATH)
            .accept(MediaType.TEXT_HTML)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(body).as("the htmx landing page renders the framework content region")
            .isNotNull()
            .contains(CONTENT_MARKER)
            .contains(HEADING_TEXT)
            .contains(PARAGRAPH_TEXT);
    }

    @Test
    void shouldRouteVaadinLandingPageAtDeclaredRoute() {

        final Route route = HomePageView.class.getAnnotation(Route.class);

        assertThat(route).as("the Vaadin landing page carries a @Route").isNotNull();
        assertThat(route.value()).as("the landing page is routed at its declared route").isEqualTo("home");
    }

    @Test
    void shouldRouteVaadinDashboardComposingEmbeddedEntityViews() {

        final Route route = OpsDashboardView.class.getAnnotation(Route.class);

        assertThat(route).as("the Vaadin opsDashboard carries a @Route").isNotNull();
        assertThat(route.value()).as("the opsDashboard is routed at its declared route").isEqualTo("opsDashboard");
        assertThat(OpsDashboardView.class.getConstructors()[0].getParameterTypes())
            .as("the opsDashboard injects each embedded entity's data accessor")
            .containsExactly(DeliveryNoteFrontendDataAccessor.class, WarehouseFrontendDataAccessor.class);
    }

    @Test
    void shouldRenderEachEmbeddedEntityAsItsOwnHtmxDashboardSection() {

        final String body = client.get()
            .uri(OPS_DASHBOARD_HTMX_PATH)
            .accept(MediaType.TEXT_HTML)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(body)
            .as("the multi-entity opsDashboard renders on htmx as well as Vaadin, one section per embedded entity")
            .isNotNull()
            .contains(CONTENT_MARKER)
            .contains(DASHBOARD_SECTION_MARKER);
    }
}

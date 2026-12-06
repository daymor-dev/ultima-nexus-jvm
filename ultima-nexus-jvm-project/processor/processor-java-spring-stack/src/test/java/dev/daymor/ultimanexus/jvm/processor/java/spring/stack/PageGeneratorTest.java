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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.PageDirective;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PageGenerator}, verifying that a declared page renders
 * on both frontend backends — including a multi-entity dashboard, which htmx
 * composes from data because it has no component model.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PageGeneratorTest {

    /** The package the page marker type is declared in. */
    private static final String PACKAGE = "com.acme.app";

    /** The frontend sub-package the generated glue lands in. */
    private static final String FRONTEND_PACKAGE = PACKAGE + ".frontend";

    /** The page marker type's simple name. */
    private static final String PAGE = "OpsDashboard";

    /** The originating processor name stamped on the generated types. */
    private static final String PROCESSOR = "com.acme.Processor";

    /** The Vaadin backend key. */
    private static final String VAADIN = "vaadin";

    /** The htmx backend key. */
    private static final String HTMX = "htmx";

    /** The embedded entity's simple name. */
    private static final String WAREHOUSE = "Warehouse";

    /** The generated Vaadin page-view type name. */
    private static final String PAGE_VIEW = PAGE + "View";

    /** The generated htmx page-controller type name. */
    private static final String PAGE_CONTROLLER = PAGE + "HtmxController";

    /** The injected accessor parameter as it appears in the generated source. */
    private static final String ACCESSOR_PARAM = "WarehouseFrontendDataAccessor warehouseAccessor";

    private static PageGenerator.EmbeddedEntity embed() {

        return new PageGenerator.EmbeddedEntity(ClassName.get(FRONTEND_PACKAGE, WAREHOUSE + "ListView"),
            ClassName.get(FRONTEND_PACKAGE, WAREHOUSE + "FrontendDataAccessor"), "warehouseAccessor", "Warehouses",
            "/ui/warehouses", ClassName.get(PACKAGE, WAREHOUSE),
            List.of(new PageGenerator.EmbeddedEntity.Column("name", "Name", "getName")));
    }

    private static PageDirective directive(final List<String> entityRefs, final List<String> backends) {

        return new PageDirective("ops", "Operations", List.of(new PageDirective.Block("HEADING", "Overview")),
            entityRefs, backends);
    }

    private static
        List<JavaFile> generate(final PageDirective directive, final List<PageGenerator.EmbeddedEntity> embeds) {

        final List<JavaFile> sink = new ArrayList<>();
        new PageGenerator(PACKAGE, PAGE, PROCESSOR, directive, embeds).appendTo(sink);
        return sink;
    }

    private static String sourceOf(final List<JavaFile> files, final String simpleName) {

        for (final JavaFile file: files) {

            if (simpleName.equals(file.typeSpec.name)) {

                return file.toString();
            }
        }
        throw new AssertionError("no generated type named " + simpleName);
    }

    @Test
    void shouldRenderTheDashboardOnBothBackendsWhenNoBackendIsNamed() {

        final List<JavaFile> files = generate(directive(List.of(WAREHOUSE), List.of()), List.of(embed()));

        // The htmx peer is the point of this test: a dashboard used to emit for Vaadin alone.
        assertThat(files).extracting(file -> file.typeSpec.name).containsExactlyInAnyOrder(PAGE_VIEW, PAGE_CONTROLLER);
    }

    @Test
    void shouldRenderEverySectionInOneResponseWhenTheHtmxDashboardIsGenerated() {

        final List<JavaFile> files = generate(directive(List.of(WAREHOUSE), List.of(HTMX)), List.of(embed()));

        final String source = sourceOf(files, PAGE_CONTROLLER);

        // The accessor is injected and handed to the section, so the rows are read while the response is
        // built rather than fetched by the browser once the page has loaded.
        assertThat(source).contains(ACCESSOR_PARAM)
            .contains("HtmxDashboardSupport.dashboardModel")
            .contains("new HtmxDashboardSection<>(\"Warehouses\", \"/ui/warehouses\", warehouseAccessor")
            .contains("new HtmxColumn<>(\"name\", \"Name\", Warehouse::getName)")
            .contains("return HtmxDashboardSupport.DASHBOARD_VIEW");
    }

    @Test
    void shouldKeepEmittingThePlainContentControllerWhenThePageEmbedsNoEntity() {

        final List<JavaFile> files = generate(directive(List.of(), List.of(HTMX)), List.of());

        final String source = sourceOf(files, PAGE_CONTROLLER);

        // A content page has no sections, so it must keep using the content model rather than the
        // dashboard one — the branch is on the directive, not on the backend.
        assertThat(source).contains("HtmxViewSupport.contentModel")
            .contains("return HtmxViewSupport.CONTENT_VIEW")
            .doesNotContain("HtmxDashboardSupport");
    }

    @Test
    void shouldEmbedEachEntityListViewWhenTheVaadinDashboardIsGenerated() {

        final List<JavaFile> files = generate(directive(List.of(WAREHOUSE), List.of(VAADIN)), List.of(embed()));

        final String source = sourceOf(files, PAGE_VIEW);

        assertThat(source).contains(ACCESSOR_PARAM).contains("new WarehouseListView(warehouseAccessor)");
    }
}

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

import dev.daymor.ultimanexus.jvm.annotation.GeneratePage;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PageContentKind;

/**
 * Dashboard showcasing a declared page that embeds an entity's list view.
 *
 * <p>
 * {@link GeneratePage} declares the page's content blocks, and
 * {@code entities} names the entities whose lists it embeds — making it a
 * dashboard rather than a static content page. Both frontend backends
 * render it: Vaadin composes the entity's generated list-view component,
 * and htmx, having no component model, renders each section's rows into
 * the same response. {@link GenerateTests} generates the page's rendering
 * tests on both backends.
 * </p>
 *
 * {@snippet :
 *
 * // Navigate to /dashboard (Vaadin) or /ui/dashboard (htmx) once the app is running.
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@GeneratePage(route = "dashboard", title = "Dashboard", entities = Portal.class, content = {
    @GeneratePage.ContentBlock(kind = PageContentKind.HEADING, text = "Operations Dashboard"),
    @GeneratePage.ContentBlock(
        kind = PageContentKind.PARAGRAPH,
        text = "A declared page embedding the Portal list on both frontend backends.")
})
@GenerateTests
public record Dashboard() {

}

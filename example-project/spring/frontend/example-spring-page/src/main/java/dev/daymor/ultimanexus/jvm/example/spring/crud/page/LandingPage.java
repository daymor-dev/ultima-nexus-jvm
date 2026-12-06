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

package dev.daymor.ultimanexus.jvm.example.spring.crud.page;

import dev.daymor.ultimanexus.jvm.annotation.GeneratePage;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PageContentKind;

/**
 * LandingPage showcasing a declared standalone page in isolation.
 *
 * <p>
 * {@link GeneratePage} declares a static, entity-free page — its route,
 * title, and ordered content blocks are all in the annotation, and the
 * generator renders them on the frontend backends. The page binds to no
 * entity and derives from no CRUD stack; it is declared, not derived, so
 * an application can ship a landing or about page without hand-writing a
 * view. {@link GenerateTests} generates the page's rendering tests: the Vaadin
 * view browserless and the htmx route over HTTP, each asserting the declared
 * title and content blocks. Nothing else in the app distracts from the page
 * feature.
 * </p>
 *
 * {@snippet :
 *
 * // Navigate to /welcome once the app is running.
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@GeneratePage(route = "welcome", title = "Welcome", content = {
    @GeneratePage.ContentBlock(kind = PageContentKind.HEADING, text = "Welcome"),
    @GeneratePage.ContentBlock(
        kind = PageContentKind.PARAGRAPH,
        text = "A standalone page declared entirely by annotation, bound to no entity."),
    @GeneratePage.ContentBlock(
        kind = PageContentKind.PARAGRAPH,
        text = "The generator renders it on the frontend from this declaration.")
})
@GenerateTests
public record LandingPage() {

}

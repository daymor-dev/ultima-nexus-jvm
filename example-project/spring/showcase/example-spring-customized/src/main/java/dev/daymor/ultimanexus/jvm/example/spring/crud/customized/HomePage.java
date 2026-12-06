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

import dev.daymor.ultimanexus.jvm.annotation.GeneratePage;
import dev.daymor.ultimanexus.jvm.annotation.PageContentKind;

/**
 * An entity-less landing page declared with {@link GeneratePage}.
 *
 * <p>
 * This showcase proves the page-declaration path: a page that binds to no entity,
 * built purely from content blocks (a heading and two paragraphs). It emits on
 * both the Vaadin and htmx backends, each rendering the same neutral content
 * model. It carries no fields and no data binding — the point is that a page is
 * the unit, not an entity.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@GeneratePage(route = "home", title = "Welcome", content = {
    @GeneratePage.ContentBlock(kind = PageContentKind.HEADING, text = "Welcome to Ultima Nexus"),
    @GeneratePage.ContentBlock(
        kind = PageContentKind.PARAGRAPH,
        text = "Compose any JVM application as a puzzle of independent, opt-in pieces."),
    @GeneratePage.ContentBlock(
        kind = PageContentKind.PARAGRAPH,
        text = "This landing page binds to no entity — it is declared, not derived.")
})
public record HomePage() {}

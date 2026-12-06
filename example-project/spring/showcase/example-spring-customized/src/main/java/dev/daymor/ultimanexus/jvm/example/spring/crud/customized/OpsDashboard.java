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
 * A multi-entity opsDashboard declared with {@link GeneratePage}.
 *
 * <p>
 * This showcase proves that a page may compose more than one entity: the
 * opsDashboard embeds the list views of {@code DeliveryNote} and {@code Warehouse}
 * under a heading. Naming no backend renders it on both — Vaadin composes each
 * entity's generated list-view component, while htmx, having no component model,
 * renders every section's rows into the same response.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@GeneratePage(route = "opsDashboard", title = "OpsDashboard", content = {
    @GeneratePage.ContentBlock(kind = PageContentKind.HEADING, text = "Overview")
}, entities = {
    DeliveryNote.class, Warehouse.class
})
public record OpsDashboard() {}

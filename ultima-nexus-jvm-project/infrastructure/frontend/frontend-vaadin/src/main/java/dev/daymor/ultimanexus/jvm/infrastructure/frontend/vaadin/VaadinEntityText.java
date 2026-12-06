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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin;

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiEntityText;

/**
 * Translates an application's own entity names and field labels on Vaadin views.
 *
 * <p>
 * The peer of the rendered frontend's equivalent, resolving the same keys so one
 * translation file serves both renderers: an application that translates
 * {@code ultima-nexus.field.track.title} sees it on its Vaadin grid and its htmx
 * table alike.
 * </p>
 *
 * <p>
 * Resolution goes through {@link VaadinText}, which reads Vaadin's own
 * {@code I18NProvider} — bridged onto Spring's message bundles — so a view gets
 * the locale Vaadin negotiated for the session rather than a request's.
 * </p>
 *
 * {@snippet :
 *
 * final String heading = VaadinEntityText.entity("Track", "Tracks");
 *
 * final List<FrontendColumn<Track>> columns = VaadinEntityText.columns("Track", declared);
 * }
 *
 * @author Malcolm Rozé
 * @see    UiEntityText
 * @since  0.9.0
 */
public final class VaadinEntityText {

    private VaadinEntityText() {

        // Not instantiable
    }

    /**
     * The entity's own name, translated when the application has translated it.
     *
     * @param  entity   the entity's simple name, as the annotation declared it.
     * @param  declared the label to fall back to.
     * @return          the text to render.
     */
    public static String entity(final String entity, final String declared) {

        return VaadinText.resolve(UiEntityText.ofEntity(entity), declared);
    }

    /**
     * The columns with their headers translated.
     *
     * @param  <M>      the entity model type.
     * @param  entity   the owning entity's simple name.
     * @param  declared the columns as the generator declared them.
     * @return          the same columns, with translated headers.
     */
    public static <M> List<FrontendColumn<M>> columns(final String entity, final List<FrontendColumn<M>> declared) {

        final List<FrontendColumn<M>> translated = new ArrayList<>(declared.size());

        for (final FrontendColumn<M> column: declared) {

            translated.add(
                new FrontendColumn<>(column.name(), field(entity, column.name(), column.header()), column.value()));
        }
        return translated;
    }

    /**
     * The form fields with their labels translated.
     *
     * @param  <M>      the entity model type.
     * @param  entity   the owning entity's simple name.
     * @param  declared the fields as the generator declared them.
     * @return          the same fields, with translated labels.
     */
    public static <
        M> List<FrontendFormField<M>> fields(final String entity, final List<FrontendFormField<M>> declared) {

        final List<FrontendFormField<M>> translated = new ArrayList<>(declared.size());

        for (final FrontendFormField<M> item: declared) {

            translated.add(item.labelled(field(entity, item.name(), item.label())));
        }
        return translated;
    }

    private static String field(final String entity, final String name, final String declared) {

        return VaadinText.resolve(UiEntityText.ofField(entity, name), declared);
    }
}

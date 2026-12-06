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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAttachment;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiEntityText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTextResolver;

/**
 * Translates an application's own entity names and field labels.
 *
 * <p>
 * The framework's chrome is a closed vocabulary it can enumerate and ship
 * translations for; an application's domain words are not. What the framework can
 * do is state the key each one is translated under and resolve it, so a consumer
 * localises its domain by adding entries to the bundle it already has.
 * </p>
 *
 * <p>
 * The declared label is the fallback, so an application that translates nothing
 * renders exactly what its annotations said — which is what these screens showed
 * before any of this existed.
 * </p>
 *
 * {@snippet :
 *
 * final String heading = HtmxEntityText.entity(resolver, "Track", "Tracks");
 *
 * final List<HtmxColumn<Track>> columns = HtmxEntityText.columns(resolver, "Track", declared);
 * }
 *
 * @author Malcolm Rozé
 * @see    UiEntityText
 * @since  0.9.0
 */
public final class HtmxEntityText {

    private HtmxEntityText() {

        // Not instantiable
    }

    /**
     * The entity's own name, translated when the application has translated it.
     *
     * @param  resolver the resolver the key is looked up through.
     * @param  entity   the entity's simple name, as the annotation declared it.
     * @param  declared the label to fall back to.
     * @return          the text to render.
     */
    public static String entity(final UiTextResolver resolver, final String entity, final String declared) {

        return resolver.resolve(UiEntityText.ofEntity(entity), declared);
    }

    /**
     * The columns with their headers translated.
     *
     * @param  <M>      the entity model type.
     * @param  resolver the resolver the keys are looked up through.
     * @param  entity   the owning entity's simple name.
     * @param  declared the columns as the generator declared them.
     * @return          the same columns, with translated headers.
     */
    public static <M> List<HtmxColumn<M>> columns(
        final UiTextResolver resolver, final String entity, final List<HtmxColumn<M>> declared) {

        final List<HtmxColumn<M>> translated = new ArrayList<>(declared.size());

        for (final HtmxColumn<M> column: declared) {

            translated.add(new HtmxColumn<>(column.name(), field(resolver, entity, column.name(), column.header()),
                column.value()));
        }
        return translated;
    }

    /**
     * The fields with their labels translated.
     *
     * @param  <M>      the entity model type.
     * @param  resolver the resolver the keys are looked up through.
     * @param  entity   the owning entity's simple name.
     * @param  declared the fields as the generator declared them.
     * @return          the same fields, with translated labels.
     */
    public static <M> List<HtmxField<M>> fields(
        final UiTextResolver resolver, final String entity, final List<HtmxField<M>> declared) {

        final List<HtmxField<M>> translated = new ArrayList<>(declared.size());

        for (final HtmxField<M> item: declared) {

            translated.add(item.labelled(field(resolver, entity, item.name(), item.label())));
        }
        return translated;
    }

    /**
     * The attachments with their labels translated, under the same keys a field of that name uses.
     *
     * {@snippet :
     *
     * List<UiAttachment> shown = HtmxEntityText.attachments(resolver, "Recording", attachments.attachments());
     * }
     *
     * @param  resolver the resolver the keys are looked up through.
     * @param  entity   the owning entity's simple name.
     * @param  declared the attachments as the generator declared them.
     * @return          the same attachments, with translated labels.
     */
    public static List<UiAttachment> attachments(
        final UiTextResolver resolver, final String entity, final List<UiAttachment> declared) {

        final List<UiAttachment> translated = new ArrayList<>(declared.size());

        for (final UiAttachment attachment: declared) {

            translated.add(attachment.labelled(field(resolver, entity, attachment.name(), attachment.label())));
        }
        return translated;
    }

    private static
        String field(final UiTextResolver resolver, final String entity, final String name, final String declared) {

        return resolver.resolve(UiEntityText.ofField(entity, name), declared);
    }
}

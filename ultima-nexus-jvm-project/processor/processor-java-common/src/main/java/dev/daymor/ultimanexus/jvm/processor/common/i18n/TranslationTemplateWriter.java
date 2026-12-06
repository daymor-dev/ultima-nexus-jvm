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

package dev.daymor.ultimanexus.jvm.processor.common.i18n;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Emits a ready-to-translate properties template for an application's own words.
 *
 * <p>
 * The framework can enumerate its own chrome, but an application's entity and field
 * names come from its annotations — so only the processor that read them can say
 * what keys a translator needs. Writing them out as a template turns "discover the
 * keys one missing label at a time" into "copy this file and translate the right
 * column".
 * </p>
 *
 * <p>
 * The template carries the English default as each value, so a partially translated
 * copy still renders readable text, and a translator can see what the sentence is
 * supposed to say.
 * </p>
 *
 * {@snippet :
 * final TranslationTemplateWriter writer = new TranslationTemplateWriter();
 * writer.addEntity("Track");
 * writer.addField("Track", "title", "Title");
 * writer.writeIfNotEmpty(environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class TranslationTemplateWriter {

    /** Where the template is written, beside the other generated resources. */
    public static final String TEMPLATE_RESOURCE = "META-INF/ultima-nexus/messages-template.properties";

    /** The prefix an entity name is keyed under. */
    private static final String ENTITY_PREFIX = "ultima-nexus.entity.";

    /** The prefix a field label is keyed under. */
    private static final String FIELD_PREFIX = "ultima-nexus.field.";

    /** The suffix of the key a conditional field's context label is translated under. */
    private static final String CONTEXT_SUFFIX = ".context";

    /** The platform-independent line separator the template uses. */
    private static final String NL = "\n";

    /**
     * What the file tells a translator before the keys start.
     * A text block rather than a run of appends: it is one fixed paragraph, and
     * building it a line at a time obscured that while saying nothing extra.
     */
    private static final String HEADER
        = """
          # Translation template for this application's own words, generated from its
          # annotations. Copy the keys into src/main/resources/messages_<language>.properties
          # and replace each value. Every key is optional: one with no entry falls back to
          # the label below, so a partly translated application still reads correctly.
          #
          # The framework's own words (buttons, headings, failures) are keyed under
          # ultima-nexus.ui.* and ultima-nexus.failure.*, and ship already translated to
          # English in ultima-nexus-messages.properties.
          """;

    /** Room for the keys, sized for a typical handful of entities. */
    private static final int INITIAL_BODY_CAPACITY = 512;

    /** Entity keys, in the order the processor saw them. */
    private final Map<String, String> entities = new LinkedHashMap<>();

    /** Field keys, in the order the processor saw them. */
    private final Map<String, String> fields = new LinkedHashMap<>();

    /** The entities whose fields have been recorded, to keep the output grouped. */
    private final Set<String> ordered = new LinkedHashSet<>();

    /**
     * Records an entity whose name a screen displays.
     *
     * @param entity the entity's simple name, as the annotation declared it.
     */
    public void addEntity(final String entity) {

        ordered.add(entity);
        entities.put(entityKey(entity), entity);
    }

    /**
     * The bundle key an entity's display name is translated under.
     *
     * <p>
     * One derivation for every frontend: the server-rendered pages resolve the
     * same key through their own text service, and a generated Compose screen
     * resolves it through the resolver in scope, so a single bundle entry names
     * the entity everywhere it appears.
     * </p>
     *
     * @param  entity the entity's simple name, as the annotation declared it.
     * @return        the key, of the form {@code ultima-nexus.entity.track}.
     */
    public static String entityKey(final String entity) {

        return ENTITY_PREFIX + entity.toLowerCase(Locale.ROOT);
    }

    /**
     * The bundle key a field's label is translated under.
     *
     * @param  entity the owning entity's simple name.
     * @param  field  the field's name.
     * @return        the key, of the form {@code ultima-nexus.field.track.title}.
     */
    public static String fieldKey(final String entity, final String field) {

        return FIELD_PREFIX + entity.toLowerCase(Locale.ROOT) + '.' + field.toLowerCase(Locale.ROOT);
    }

    /**
     * Records a field whose label a screen displays.
     *
     * @param entity the owning entity's simple name.
     * @param field  the field's name.
     * @param label  the English label the generated screen shows today.
     */
    public void addField(final String entity, final String field, final String label) {

        ordered.add(entity);
        fields.put(fieldKey(entity, field), label);
    }

    /**
     * Records the label a form shows a conditional field under, naming the chosen related row with {@code {0}}.
     *
     * <p>
     * Its own key rather than the field's, because it reads differently: "Position in {0}" heads the form's input,
     * while the list's column stays "Track number".
     * </p>
     *
     * {@snippet :
     *
     * writer.addContextLabel("Track", "trackNumber", "Position in {0}");
     * }
     *
     * @param entity the owning entity's simple name.
     * @param field  the field's name.
     * @param label  the English context label.
     */
    public void addContextLabel(final String entity, final String field, final String label) {

        ordered.add(entity);
        fields.put(fieldKey(entity, field) + CONTEXT_SUFFIX, label);
    }

    /**
     * Whether nothing has been recorded.
     *
     * @return {@code true} when the template would be empty.
     */
    public boolean isEmpty() {

        return entities.isEmpty() && fields.isEmpty();
    }

    /**
     * Writes the template, unless nothing was recorded.
     *
     * <p>
     * Skipped when empty rather than writing an empty file, because an application
     * with no generated frontend has nothing to translate and should not be handed a
     * file suggesting otherwise.
     * </p>
     *
     * @param environment the host compiler services.
     */
    public void writeIfNotEmpty(final SourceEnvironment environment) {

        if (isEmpty()) {

            return;
        }
        environment.output().writeAggregateResource(TEMPLATE_RESOURCE, build());
    }

    /**
     * The template's text.
     *
     * @return the properties content, grouped by entity.
     */
    String build() {

        final StringBuilder text = new StringBuilder(HEADER.length() + INITIAL_BODY_CAPACITY);
        text.append(HEADER);

        for (final String entity: ordered) {

            text.append(NL).append("# ").append(entity).append(NL);
            appendMatching(text, entities, ENTITY_PREFIX + entity.toLowerCase(Locale.ROOT));
            appendMatching(text, fields, FIELD_PREFIX + entity.toLowerCase(Locale.ROOT) + '.');
        }

        return text.toString();
    }

    private static
        void appendMatching(final StringBuilder text, final Map<String, String> source, final String prefix) {

        for (final Map.Entry<String, String> entry: source.entrySet()) {

            if (entry.getKey().startsWith(prefix)) {

                text.append(entry.getKey()).append('=').append(entry.getValue()).append(NL);
            }
        }
    }

    /**
     * The keys recorded so far, for a caller that verifies completeness.
     *
     * @return every key the template carries, in output order.
     */
    public Collection<String> keys() {

        final Set<String> all = new LinkedHashSet<>(entities.keySet());
        all.addAll(fields.keySet());

        return all;
    }
}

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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.Locale;

/**
 * The keys under which an application's own words are translated.
 *
 * <p>
 * Entity names and field labels come from the annotations, so the framework cannot
 * enumerate them the way it enumerates its own chrome — but it can state where
 * their translations live. A consumer then localises its domain by adding entries,
 * with no framework change and no risk of colliding with a framework word.
 * </p>
 *
 * <p>
 * Untranslated is the normal case: the generated screens fall back to the label the
 * annotation declared, which is what they showed before this existed.
 * </p>
 *
 * {@snippet :
 *
 * final String heading = resolver.resolve(UiEntityText.ofEntity("Track"), "Track");
 *
 * final String label = resolver.resolve(UiEntityText.ofField("Track", "title"), "Title");
 * }
 *
 * @author Malcolm Rozé
 * @see    UiTextResolver
 * @since  0.9.0
 */
public final class UiEntityText {

    /** The prefix under which an application's entity names are keyed. */
    private static final String ENTITY_PREFIX = "ultima-nexus.entity.";

    /** The prefix under which an application's field labels are keyed. */
    private static final String FIELD_PREFIX = "ultima-nexus.field.";

    private UiEntityText() {

        // Not instantiable
    }

    /**
     * The key an entity's own name is translated under.
     *
     * @param  entity the entity's simple name, as the annotation declared it.
     * @return        the key, of the form {@code ultima-nexus.entity.track}.
     */
    public static String ofEntity(final String entity) {

        return ENTITY_PREFIX + entity.toLowerCase(Locale.ROOT);
    }

    /**
     * The key a field's label is translated under.
     *
     * <p>
     * Scoped by entity, because the same field name legitimately reads differently
     * on two entities — a {@code title} on a track and on a playlist may want
     * different words in a language that inflects.
     * </p>
     *
     * @param  entity the owning entity's simple name.
     * @param  field  the field's name.
     * @return        the key, of the form {@code ultima-nexus.field.track.title}.
     */
    public static String ofField(final String entity, final String field) {

        return FIELD_PREFIX + entity.toLowerCase(Locale.ROOT) + '.' + field.toLowerCase(Locale.ROOT);
    }
}

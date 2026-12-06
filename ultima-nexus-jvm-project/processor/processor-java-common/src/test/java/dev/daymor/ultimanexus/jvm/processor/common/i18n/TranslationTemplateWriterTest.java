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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the generated translation template.
 *
 * <p>
 * The template is what a consumer copies to add a language, so it has to be a valid
 * properties file and it has to carry the label a translator is replacing — a key
 * with no English beside it tells them nothing about what the sentence means.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TranslationTemplateWriterTest {

    /** An entity name the tests key. */
    private static final String TRACK = "Track";

    /** A field name the tests key. */
    private static final String TITLE_FIELD = "title";

    /** The English label the tests expect to be carried through. */
    private static final String TITLE = "Title";

    /** The key an entity name is expected under. */
    private static final String TRACK_ENTITY_KEY = "ultima-nexus.entity.track";

    /** The prefix a track field is expected under. */
    private static final String TRACK_FIELD_PREFIX = "ultima-nexus.field.track";

    /** The key a track's title is expected under. */
    private static final String TRACK_TITLE_KEY = TRACK_FIELD_PREFIX + ".title";

    /** A multi-word label, proving the value survives verbatim. */
    private static final String TRACK_NUMBER = "Track number";

    /** The writer under test. */
    private final TranslationTemplateWriter writer = new TranslationTemplateWriter();

    private static Properties parse(final String text) throws IOException {

        final Properties parsed = new Properties();

        try (Reader reader = new InputStreamReader(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)),
            StandardCharsets.UTF_8)) {

            parsed.load(reader);
        }

        return parsed;
    }

    @Test
    void shouldWriteNothingWhenNoFrontendWasGenerated() {

        assertThat(writer.isEmpty()).isTrue();
    }

    @Test
    void shouldKeyAnEntityByItsLowerCasedName() throws IOException {

        writer.addEntity(TRACK);

        assertThat(parse(writer.build())).containsEntry(TRACK_ENTITY_KEY, TRACK);
    }

    // Scoped by entity, because the same field name reads differently on two entities in a
    // language that inflects.
    @Test
    void shouldScopeTheFieldKeyByItsOwningEntity() throws IOException {

        writer.addField(TRACK, TITLE_FIELD, TITLE);
        writer.addField("Playlist", TITLE_FIELD, TITLE);

        assertThat(parse(writer.build())).containsEntry(TRACK_TITLE_KEY, TITLE)
            .containsEntry("ultima-nexus.field.playlist.title", TITLE);
    }

    // The English beside each key is what a translator replaces; a bare key would leave them
    // guessing what the word is supposed to mean.
    @Test
    void shouldCarryTheEnglishLabelAsEachValue() throws IOException {

        writer.addField(TRACK, "trackNumber", TRACK_NUMBER);

        assertThat(parse(writer.build())).containsEntry("ultima-nexus.field.track.tracknumber", TRACK_NUMBER);
    }

    @Test
    void shouldGroupEveryEntitysKeysTogether() {

        writer.addEntity(TRACK);
        writer.addField(TRACK, TITLE_FIELD, TITLE);
        final String album = "Album";
        writer.addEntity(album);
        writer.addField(album, "name", "Name");

        final String text = writer.build();

        assertThat(text.indexOf(TRACK_ENTITY_KEY)).isLessThan(text.indexOf(TRACK_FIELD_PREFIX));
        assertThat(text.indexOf(TRACK_FIELD_PREFIX)).isLessThan(text.indexOf("ultima-nexus.entity.album"));
    }

    @Test
    void shouldTellTheReaderWhereTheFrameworksOwnWordsLive() {

        writer.addEntity(TRACK);

        assertThat(writer.build()).contains("ultima-nexus.ui.").contains("ultima-nexus.failure.");
    }

    @Test
    void shouldReportEveryKeyItCarries() {

        writer.addEntity(TRACK);
        writer.addField(TRACK, TITLE_FIELD, TITLE);

        assertThat(writer.keys()).containsExactly(TRACK_ENTITY_KEY, TRACK_TITLE_KEY);
    }
}

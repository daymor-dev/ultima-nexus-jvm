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

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiFailure;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiOpsText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiPreferenceText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiValidationText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiWord;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the shipped translation bundle.
 *
 * <p>
 * The bundle is what a consumer copies to translate the framework's own
 * sentences, so a key it omits is a sentence nobody can translate, and a key
 * whose wording has drifted from the enum is worse than a missing one — the
 * fallback would then differ from the default language.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class UiTextBundleTest {

    /** The bundle shipped for an application to copy and translate. */
    private static final String BUNDLE_PATH = "ultima-nexus-messages.properties";

    /** The bundle's name as Spring's message source is given it. */
    private static final String BASENAME = "ultima-nexus-messages";

    /** A key every language of the bundle translates. */
    private static final String SAVE_KEY = "ultima-nexus.ui.save";

    /** The assertion description naming which entry is missing. */
    private static final String ENTRY_DESCRIPTION = "bundle entry for %s";

    /** The assertion description naming whose wording drifted. */
    private static final String WORDING_DESCRIPTION = "default wording for %s";

    /** The prefix of the schedule outcome words. */
    private static final String OUTCOME = "ultima-nexus.schedule.outcome.";

    /** The keys the multiplatform client raises but a rendered page cannot. */
    private static final String[] CLIENT_ONLY_KEYS = {
        "ultima-nexus.failure.offline", "ultima-nexus.failure.timeout",
        // The Compose appearance menu announces which entry is in use, because colour alone is the
        // one signal a screen reader misses. A rendered page needs no equivalent: an HTML radio
        // conveys its own checked state, so these two exist only on the client.
        "ultima-nexus.ui.appearance.selected", "ultima-nexus.ui.appearance.not.selected",
        // The Compose shell's skip link; a rendered page writes its own, so the key exists only on the client.
        "ultima-nexus.ui.skip.to.content",
        // The Compose screens frame a chosen picture on the device before sending it; a rendered page
        // offers no in-browser crop, so the crop dialog's words exist only on the client.
        "ultima-nexus.ui.image", "ultima-nexus.ui.choose.image", "ultima-nexus.ui.crop.image",
        "ultima-nexus.ui.crop.hint", "ultima-nexus.ui.crop.area", "ultima-nexus.ui.crop.position",
        "ultima-nexus.ui.crop.not.placed", "ultima-nexus.ui.crop.move.left", "ultima-nexus.ui.crop.move.up",
        "ultima-nexus.ui.crop.move.right", "ultima-nexus.ui.crop.move.down", "ultima-nexus.ui.crop.grow.left",
        "ultima-nexus.ui.crop.shrink.left", "ultima-nexus.ui.crop.grow.top", "ultima-nexus.ui.crop.shrink.top",
        "ultima-nexus.ui.crop.grow.right", "ultima-nexus.ui.crop.shrink.right", "ultima-nexus.ui.crop.grow.bottom",
        "ultima-nexus.ui.crop.shrink.bottom", "ultima-nexus.ui.crop.shape", "ultima-nexus.ui.crop.free",
        "ultima-nexus.ui.rotate.left", "ultima-nexus.ui.rotate.right", "ultima-nexus.ui.straighten",
        "ultima-nexus.ui.crop.reset", "ultima-nexus.ui.crop.failed", "ultima-nexus.ui.use.crop",
        "ultima-nexus.ui.image.not.previewable", "ultima-nexus.ui.image.not.accepted",
        "ultima-nexus.ui.images.unsupported",
        // What a scheduled run did (ScheduleRunDetail): the Compose admin screens word it from these keys, a
        // rendered page does not show schedules, so they exist only on the client.
        "ultima-nexus.schedule.run.nothing-pending", "ultima-nexus.schedule.run.completed",
        "ultima-nexus.schedule.run.partial", "ultima-nexus.schedule.run.paused",
        "ultima-nexus.schedule.run.quota-exhausted", "ultima-nexus.schedule.count.batches",
        "ultima-nexus.schedule.count.queued", "ultima-nexus.schedule.count.removed",
        "ultima-nexus.schedule.count.deleted",
        // How a run is worded and followed (RunReport, the run-progress follower): the outcome words and the sweep
        // names of the schedule screens, the five states of a run, its counts, and the follow messages. Only the
        // Compose admin screens show them.
        "ultima-nexus.schedule.outcome.succeeded", "ultima-nexus.schedule.outcome.failed",
        "ultima-nexus.schedule.outcome.running", "ultima-nexus.schedule.outcome.skipped",
        "ultima-nexus.schedule.outcome.not-owned", "ultima-nexus.schedule.sweep.enrichment",
        "ultima-nexus.schedule.sweep.embedding", "ultima-nexus.run.state.queued", "ultima-nexus.run.state.running",
        "ultima-nexus.run.state.done", "ultima-nexus.run.state.failed", "ultima-nexus.run.state.not-needed",
        "ultima-nexus.run.progress.batches", "ultima-nexus.run.progress.rows", "ultima-nexus.run.progress.elapsed",
        "ultima-nexus.run.following", "ultima-nexus.run.unavailable", "ultima-nexus.run.timed-out",
        // Why the background work of a run waits to retry or failed (RunAttempts): the retry line, the attempts, and
        // the reason keys the server names in RunFailure.
        "ultima-nexus.run.retrying", "ultima-nexus.run.attempts", "ultima-nexus.run.failure.ai-provider-unavailable",
        "ultima-nexus.run.failure.ai-rate-limited", "ultima-nexus.run.failure.ai-upstream-error",
        "ultima-nexus.run.failure.ai-quota-exhausted", "ultima-nexus.run.failure.unknown"
    };

    // Read through a Reader rather than the raw stream so the file's UTF-8 encoding is explicit:
    // Properties.load(InputStream) is defined as ISO-8859-1, which would silently mangle every
    // accented and Japanese translation a consumer adds.
    private static Properties bundle() throws IOException {

        final Properties properties = new Properties();

        try (InputStream stream = Thread.currentThread().getContextClassLoader().getResourceAsStream(BUNDLE_PATH);
            Reader reader
                = new InputStreamReader(Objects.requireNonNull(stream, BUNDLE_PATH), StandardCharsets.UTF_8)) {

            properties.load(reader);
        }

        return properties;
    }

    @Test
    void shouldCarryEveryRenderedFailureKey() throws IOException {

        final Properties properties = bundle();

        for (final UiFailure failure: UiFailure.values()) {

            assertThat(properties.getProperty(failure.messageKey())).as(ENTRY_DESCRIPTION, failure).isNotNull();
        }
    }

    @Test
    void shouldWordEveryEntryExactlyAsTheEnumDoes() throws IOException {

        final Properties properties = bundle();

        for (final UiFailure failure: UiFailure.values()) {

            assertThat(properties.getProperty(failure.messageKey())).as(WORDING_DESCRIPTION, failure)
                .isEqualTo(failure.message());
        }
    }

    // The client's own vocabulary is not on this module's classpath, so the two keys it adds are
    // asserted by name. A rendered page never reports being offline from itself, but the bundle
    // still carries them: one file an application translates covers every frontend it ships.
    @Test
    void shouldCarryTheClientOnlyKeysToo() throws IOException {

        final Properties properties = bundle();

        for (final String key: CLIENT_ONLY_KEYS) {

            assertThat(properties.getProperty(key)).as(ENTRY_DESCRIPTION, key).isNotNull();
        }
    }

    @Test
    void shouldHoldNothingButTheFrameworksOwnKeys() throws IOException {

        assertThat(bundle().stringPropertyNames()).allSatisfy(key -> assertThat(key).startsWith("ultima-nexus."))
            .hasSize(UiFailure.values().length + CLIENT_ONLY_KEYS.length + words().size());
    }

    // Both catalogues, as one vocabulary: they are separate enumerations for separate concerns,
    // but a translation file cannot tell which one a key came from and must not have to.
    private static List<UiWord> words() {

        final List<UiWord> all = new ArrayList<>(Arrays.asList(UiText.values()));
        all.addAll(Arrays.asList(UiOpsText.values()));
        all.addAll(Arrays.asList(UiPreferenceText.values()));
        all.addAll(Arrays.asList(UiValidationText.values()));

        return all;
    }

    @Test
    void shouldCarryEveryOnScreenWord() throws IOException {

        final Properties properties = bundle();

        for (final UiWord word: words()) {

            assertThat(properties.getProperty(word.messageKey())).as(ENTRY_DESCRIPTION, word).isNotNull();
        }
    }

    @Test
    void shouldWordEveryOnScreenEntryExactlyAsTheEnumDoes() throws IOException {

        final Properties properties = bundle();

        for (final UiWord word: words()) {

            assertThat(properties.getProperty(word.messageKey())).as(WORDING_DESCRIPTION, word).isEqualTo(word.text());
        }
    }

    // Keyed from the constant name, so a word cannot be added without getting a key and the key
    // cannot drift from the constant it names.
    @Test
    void shouldDeriveEveryOnScreenKeyFromItsConstantName() {

        for (final UiWord word: words()) {

            assertThat(word.messageKey())
                .isEqualTo("ultima-nexus.ui." + word.name().toLowerCase(Locale.ROOT).replace('_', '.'));
        }
    }

    @Test
    void shouldKeepEveryKeyLowerCaseSoLookupsIgnoreTheLocale() throws IOException {

        assertThat(bundle().stringPropertyNames())
            .allSatisfy(key -> assertThat(key).isEqualTo(key.toLowerCase(Locale.ROOT)));
    }

    private static Properties french() throws IOException {

        final Properties properties = new Properties();

        try (InputStream stream
            = Thread.currentThread().getContextClassLoader().getResourceAsStream("ultima-nexus-messages_fr.properties");
            Reader reader = new InputStreamReader(Objects.requireNonNull(stream, "fr"), StandardCharsets.UTF_8)) {

            properties.load(reader);
        }
        return properties;
    }

    // French typography (Imprimerie nationale, Academie francaise): a no-break space before a colon and a narrow
    // no-break space before ; ! ? and %, so a line never breaks between a word and its mark, and the typographic
    // apostrophe, which also needs no doubling in a message that has a placeholder.
    @Test
    void shouldSetTheFrenchBundleWithFrenchTypography() throws IOException {

        final Properties fr = french();

        assertThat(fr.stringPropertyNames()).isNotEmpty().allSatisfy(key -> {

            final String text = fr.getProperty(key);

            assertThat(text).as("straight apostrophe in %s", key).doesNotContain("'");
            assertThat(text).as("plain space before a colon in %s", key).doesNotContain(" :");
            assertThat(text).as("plain space before ; ! ? or %% in %s", key)
                .doesNotContain(" ;")
                .doesNotContain(" !")
                .doesNotContain(" ?")
                .doesNotContain(" %");
        });
    }

    @Test
    void shouldTranslateTheOutcomeWordsInFrench() throws IOException {

        final Properties fr = french();

        assertThat(fr.getProperty(OUTCOME + "succeeded")).isEqualTo("Réussi");
        assertThat(fr.getProperty(OUTCOME + "running")).isEqualTo("En cours");
        assertThat(fr.getProperty(OUTCOME + "failed")).isEqualTo("Échec");
    }

    // The shipped French and Japanese are found by the server's own MessageSource with no configuration beyond the
    // basename the framework already registers; a language the framework does not ship falls back to English, never to
    // the JVM's default locale.
    @Test
    void shouldResolveTheShippedFrenchAndJapaneseThroughSpringsMessageSource() {

        final ResourceBundleMessageSource messages = new ResourceBundleMessageSource();

        messages.setBasename(BASENAME);
        messages.setDefaultEncoding(StandardCharsets.UTF_8.name());
        messages.setFallbackToSystemLocale(false);

        assertThat(messages.getMessage(SAVE_KEY, null, Locale.FRENCH)).isEqualTo("Enregistrer");
        assertThat(messages.getMessage(SAVE_KEY, null, Locale.JAPANESE)).isEqualTo("保存");
        assertThat(messages.getMessage(SAVE_KEY, null, Locale.GERMAN)).isEqualTo("Save");
    }
}

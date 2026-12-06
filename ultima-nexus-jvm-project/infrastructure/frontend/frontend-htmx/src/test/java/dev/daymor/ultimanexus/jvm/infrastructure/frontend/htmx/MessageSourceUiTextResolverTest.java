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

import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiFailure;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiLocaleSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the message-bundle text resolver.
 *
 * <p>
 * A real {@link StaticMessageSource} rather than a mock: the behaviour under test
 * is Spring's own fallback rule for a missing code, and a mock would assert what
 * this test was written to find out.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MessageSourceUiTextResolverTest {

    /** The locale the bundles in these tests are registered under. */
    private static final Locale FRENCH = Locale.FRENCH;

    /** A French translation of the conflict message. */
    private static final String CONFLICT_IN_FRENCH = "Déjà modifié.";

    /** A French translation of the validation message. */
    private static final String INVALID_IN_FRENCH = "À corriger.";

    /** A Japanese translation of the validation message. */
    private static final String INVALID_IN_JAPANESE = "修正が必要です。";

    @Test
    void shouldReturnTheTranslationWhenTheKeyIsRegistered() {

        final StaticMessageSource messages = new StaticMessageSource();
        messages.addMessage(UiFailure.CONFLICT.messageKey(), FRENCH, CONFLICT_IN_FRENCH);
        final MessageSourceUiTextResolver resolver = new MessageSourceUiTextResolver(() -> messages, () -> FRENCH);

        final String shown = resolver.resolve(UiFailure.CONFLICT);

        assertThat(shown).isEqualTo(CONFLICT_IN_FRENCH);
    }

    @Test
    void shouldFallBackToTheEnumWordingWhenTheKeyIsAbsent() {

        final StaticMessageSource empty = new StaticMessageSource();
        final MessageSourceUiTextResolver resolver = new MessageSourceUiTextResolver(() -> empty, () -> FRENCH);

        final String shown = resolver.resolve(UiFailure.NOT_FOUND);

        assertThat(shown).isEqualTo(UiFailure.NOT_FOUND.message());
    }

    // The whole point of the locale seam: the same resolver answers differently per reader, and a
    // resolver that ignored the source would pass every other test in this class.
    @Test
    void shouldAnswerInTheLocaleTheSourceReports() {

        final StaticMessageSource messages = new StaticMessageSource();
        messages.addMessage(UiFailure.INVALID.messageKey(), FRENCH, INVALID_IN_FRENCH);
        messages.addMessage(UiFailure.INVALID.messageKey(), Locale.JAPANESE, INVALID_IN_JAPANESE);
        final Locale[] reading = {
            FRENCH
        };
        final UiLocaleSource locales = () -> reading[0];
        final MessageSourceUiTextResolver resolver = new MessageSourceUiTextResolver(() -> messages, locales);

        final String french = resolver.resolve(UiFailure.INVALID);
        reading[0] = Locale.JAPANESE;
        final String japanese = resolver.resolve(UiFailure.INVALID);

        assertThat(french).isEqualTo(INVALID_IN_FRENCH);
        assertThat(japanese).isEqualTo(INVALID_IN_JAPANESE);
    }

    @Test
    void shouldTakeTheRequestLocaleWhenBuiltForTheRenderedPage() {

        final StaticMessageSource messages = new StaticMessageSource();

        final MessageSourceUiTextResolver resolver = MessageSourceUiTextResolver.ofRequestLocale(() -> messages);

        assertThat(resolver.resolve(UiFailure.UNKNOWN)).isEqualTo(UiFailure.UNKNOWN.message());
    }

    // The reason the indirection exists: a deserialized Vaadin session reaches this with no
    // bundles, and the guarantee of a readable sentence must survive that.
    @Test
    void shouldFallBackWhenNoBundlesAreReachable() {

        final MessageSourceUiTextResolver resolver = new MessageSourceUiTextResolver(() -> null, () -> FRENCH);

        assertThat(resolver.resolve(UiFailure.SERVER_ERROR)).isEqualTo(UiFailure.SERVER_ERROR.message());
    }
}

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

import java.util.Locale;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.server.DefaultErrorHandler;
import com.vaadin.flow.server.ErrorEvent;
import com.vaadin.flow.server.ErrorHandler;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiFailure;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTextResolver;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the Vaadin failure notification.
 *
 * <p>
 * A real Vaadin UI session, because that is the only thing that makes the handler
 * reachable: {@code ErrorHandler} fires on a UI event, so an HTTP request against the
 * running application never triggers it and never proves it shows a readable
 * sentence. The browserless harness supplies the session in-process.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    VaadinFailureNotifier
 * @since  0.9.0
 */
class VaadinFailureNotifierIT extends BrowserlessTest {

    /** A message no person should ever be shown. */
    private static final String VENDOR_MESSAGE = "could not execute statement; SQL [n/a]";

    // The handler the notifier installs, driven directly. serviceInit only ADDS a session-init
    // listener and Vaadin's own firing of those is not public, so a test that went through
    // serviceInit would install nothing and assert against Vaadin's default handler instead.
    private static void raise(final UiTextResolver text, final Exception failure) {

        final ErrorHandler notifier = new VaadinFailureNotifier(text).handler();

        assertThat(notifier).isNotInstanceOf(DefaultErrorHandler.class);
        handle(notifier, failure);
    }

    @Test
    void shouldShowOneReadableSentenceRatherThanTheVendorsWords() {

        raise(UiTextResolver.identity(), new IllegalStateException(VENDOR_MESSAGE));

        assertThat(find(Notification.class).all()).isNotEmpty()
            .allSatisfy(shown -> assertThat(test(shown).getText()).isEqualTo(UiFailure.UNKNOWN.message())
                .doesNotContain(VENDOR_MESSAGE));
    }

    // Vaadin hands the handler the listener's failure wrapped, so the classification has to look past the wrapper.
    @Test
    void shouldSayTheRowIsGoneWhenTheFrameworkReportsItUnknown() {

        raise(UiTextResolver.identity(), new IllegalStateException(new NotFoundException("Depot", "d-1")));

        assertThat(find(Notification.class).all()).isNotEmpty()
            .allSatisfy(shown -> assertThat(test(shown).getText()).isEqualTo(UiFailure.NOT_FOUND.message()));
    }

    @Test
    void shouldShowTheTranslationWhenTheApplicationSuppliesOne() {

        final String japanese = "問題が発生しました。もう一度お試しください。";

        raise((key, fallback) -> japanese, new IllegalStateException(VENDOR_MESSAGE));

        assertThat(find(Notification.class).all()).isNotEmpty()
            .allSatisfy(shown -> assertThat(test(shown).getText()).isEqualTo(japanese));
    }

    @Test
    void shouldKeepTheLocaleTheUiIsReading() {

        UI.getCurrent().setLocale(Locale.JAPANESE);

        assertThat(VaadinLocaleSupport.currentLocale()).isEqualTo(Locale.JAPANESE);
        assertThat(VaadinLocaleSupport.localeSource(Locale.ENGLISH).currentLocale()).isEqualTo(Locale.JAPANESE);
    }

    /**
     * Invokes the handler's contract on one failure.
     *
     * <p>
     * A named method because PMD's {@code GuardLogStatement} matches any
     * {@code x.error(...)} call by name and Vaadin's {@code ErrorHandler} happens to
     * use it, while Checkstyle forbids the trailing {@code NOPMD} that would silence
     * it. The suppression lives on this one method instead of on a shared ruleset.
     * </p>
     *
     * @param notifier the handler under test.
     * @param failure  the failure to raise through it.
     */
    @SuppressWarnings("PMD.GuardLogStatement")
    private static void handle(final ErrorHandler notifier, final Exception failure) {

        notifier.error(new ErrorEvent(failure));
    }
}

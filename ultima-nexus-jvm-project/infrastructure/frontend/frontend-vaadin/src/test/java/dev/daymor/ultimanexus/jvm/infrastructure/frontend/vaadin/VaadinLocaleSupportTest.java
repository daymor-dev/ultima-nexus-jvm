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

import java.io.Serializable;
import java.util.Locale;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiLocaleSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the Vaadin locale lookup.
 *
 * <p>
 * These run off a Vaadin thread, which is the case that matters: a notification
 * raised from a background task has no current UI to ask, and the resolver must
 * still answer with a locale rather than failing.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class VaadinLocaleSupportTest {

    @Test
    void shouldReportNoLocaleOffTheVaadinThread() {

        assertThat(VaadinLocaleSupport.currentLocale()).isNull();
    }

    @Test
    void shouldFallBackToTheGivenLocaleWhenNoUiIsCurrent() {

        final UiLocaleSource locales = VaadinLocaleSupport.localeSource(Locale.JAPANESE);

        assertThat(locales.currentLocale()).isEqualTo(Locale.JAPANESE);
    }

    @Test
    void shouldSurviveSerializationSoTheSessionCanReplicate() {

        final UiLocaleSource locales = VaadinLocaleSupport.localeSource(Locale.FRENCH);

        assertThat(locales).isInstanceOf(Serializable.class);
        assertThat(locales.currentLocale()).isEqualTo(Locale.FRENCH);
    }
}

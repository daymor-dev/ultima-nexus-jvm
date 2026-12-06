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

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the user-facing failure vocabulary.
 *
 * <p>
 * The wording is the contract here: these assert that no message can leak a
 * developer's vocabulary onto a page, which is the whole reason the type exists.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class UiFailureTest {

    /** HTTP statuses the framework's own REST layer answers with. */
    private static final int UNAUTHORIZED = 401;

    /** HTTP 403. */
    private static final int FORBIDDEN = 403;

    /** HTTP 404. */
    private static final int NOT_FOUND = 404;

    /** HTTP 409. */
    private static final int CONFLICT = 409;

    /** HTTP 422. */
    private static final int UNPROCESSABLE = 422;

    /** HTTP 429. */
    private static final int TOO_MANY_REQUESTS = 429;

    /** HTTP 500. */
    private static final int SERVER_ERROR = 500;

    /** HTTP 503. */
    private static final int UNAVAILABLE = 503;

    /** A status the framework never answers with, so it must fall through to unknown. */
    private static final int UNMAPPED = 418;

    /** Words that mean something to a developer and nothing to anyone else. */
    private static final List<String> DEVELOPER_WORDS = List.of("exception", "null", "stack", "sql", "http", "status",
        "server error", "internal", "token", "json", "parse", "constraint", "timeout");

    @Test
    void shouldGiveEveryFailureOneSentenceAnyoneCanRead() {

        for (final UiFailure failure: UiFailure.values()) {

            assertThat(failure.message()).as("%s", failure).isNotBlank().endsWith(".").doesNotContain("_");
        }
    }

    @Test
    void shouldNameNothingThatOnlyMeansSomethingToDevelopers() {

        for (final UiFailure failure: UiFailure.values()) {

            final String message = failure.message().toLowerCase(Locale.ROOT);

            for (final String word: DEVELOPER_WORDS) {

                assertThat(message).as("%s must not say '%s'", failure, word).doesNotContain(word);
            }
        }
    }

    @Test
    void shouldOfferRetryOnlyWhereRepeatingTheRequestCouldHelp() {

        assertThat(UiFailure.SERVER_ERROR.retryable()).isTrue();
        assertThat(UiFailure.THROTTLED.retryable()).isTrue();
        assertThat(UiFailure.UNAUTHENTICATED.retryable()).as("retrying a rejected credential cannot succeed").isFalse();
        assertThat(UiFailure.INVALID.retryable()).as("retrying refused values cannot succeed").isFalse();
    }

    @Test
    void shouldClassifyTheStatusesTheFrameworksOwnRestLayerAnswersWith() {

        assertThat(UiFailure.ofStatus(UNAUTHORIZED)).isEqualTo(UiFailure.UNAUTHENTICATED);
        assertThat(UiFailure.ofStatus(FORBIDDEN)).isEqualTo(UiFailure.FORBIDDEN);
        assertThat(UiFailure.ofStatus(NOT_FOUND)).isEqualTo(UiFailure.NOT_FOUND);
        assertThat(UiFailure.ofStatus(UNPROCESSABLE)).as("the REST layer rejects a write with 422")
            .isEqualTo(UiFailure.INVALID);
        assertThat(UiFailure.ofStatus(CONFLICT)).isEqualTo(UiFailure.CONFLICT);
        assertThat(UiFailure.ofStatus(TOO_MANY_REQUESTS)).isEqualTo(UiFailure.THROTTLED);
    }

    @Test
    void shouldTreatEveryServerStatusAsOurFaultAndEveryOtherAsUnknown() {

        assertThat(UiFailure.ofStatus(SERVER_ERROR)).isEqualTo(UiFailure.SERVER_ERROR);
        assertThat(UiFailure.ofStatus(UNAVAILABLE)).isEqualTo(UiFailure.SERVER_ERROR);
        assertThat(UiFailure.ofStatus(UNMAPPED)).as("an unmapped status must never be guessed at")
            .isEqualTo(UiFailure.UNKNOWN);
    }

    @Test
    void shouldDeriveTheKeyFromEveryConstantName() {

        for (final UiFailure failure: UiFailure.values()) {

            assertThat(failure.messageKey())
                .isEqualTo("ultima-nexus.failure." + failure.name().toLowerCase(Locale.ROOT));
        }
    }

    @Test
    void shouldGiveEveryFailureItsOwnKey() {

        final List<String> keys = Arrays.stream(UiFailure.values()).map(UiFailure::messageKey).toList();

        assertThat(keys).doesNotHaveDuplicates();
    }

    @Test
    void shouldFallBackToTheBuiltInWordingWhenNothingIsTranslated() {

        final UiTextResolver resolver = UiTextResolver.identity();

        for (final UiFailure failure: UiFailure.values()) {

            assertThat(resolver.resolve(failure)).isEqualTo(failure.message());
        }
    }

    @Test
    void shouldRenderTheTranslationWhenOneExists() {

        final String translated = "Déjà modifié.";
        final UiTextResolver resolver = (key, fallback) -> {

            if (UiFailure.CONFLICT.messageKey().equals(key)) {

                return translated;
            }

            return fallback;
        };

        assertThat(resolver.resolve(UiFailure.CONFLICT)).isEqualTo(translated);
        assertThat(resolver.resolve(UiFailure.NOT_FOUND)).isEqualTo(UiFailure.NOT_FOUND.message());
    }
}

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

package dev.daymor.ultimanexus.jvm.processor.common.schedule;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CronSyntax}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CronSyntaxTest {

    @ParameterizedTest
    @ValueSource(strings = {
        "0 0 2 * * *", "*/15 * * * * *", "0 0 0 1 1 *", "0 30 9-17 * * MON-FRI", "0 0 12 ? * WED", "0 0 0 L * *",
        "0 0 0 15W * *", "0 0 0 ? * 6#3", "0 0 0 ? * FRIL", "0 0,30 * * * *", "0 0 8 * JAN-MAR *", "@daily", "@HOURLY",
        "@yearly", "0 0 0 * * 7"
    })
    void shouldAcceptWellFormedExpression(final String expression) {

        assertThat(CronSyntax.validate(expression)).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "0 0 2 * *", "0 0 2 * * * *", "60 0 2 * * *", "0 0 24 * * *", "0 0 0 32 * *", "0 0 0 * 13 *", "0 0 0 * * 8",
        "0 0 0 * * MONDAY", "0 0 x * * *", "0 0 2 * * ", "@nightly", "0 0 */0 * * *", "0 0 2,, * * *", "0 0 2 * * FOO"
    })
    void shouldRejectMalformedExpression(final String expression) {

        assertThat(CronSyntax.validate(expression)).isNotNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "", "   "
    })
    void shouldRejectEmptyExpression(final String expression) {

        assertThat(CronSyntax.validate(expression)).contains("must not be empty");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "0 0 2 * *", "0 0 2 * * * *"
    })
    void shouldNameFieldCountWhenWrongNumberOfFields(final String expression) {

        assertThat(CronSyntax.validate(expression)).contains("exactly 6 space-separated fields");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "60 0 2 * * *", "0 60 2 * * *"
    })
    void shouldNameOffendingFieldWhenValueOutOfRange(final String expression) {

        assertThat(CronSyntax.validate(expression)).contains("outside the allowed range");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "@nightly", "@never"
    })
    void shouldNameMacroWhenUnknown(final String expression) {

        assertThat(CronSyntax.validate(expression)).contains("not a known cron macro");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "0 0 2 * * *", "@daily"
    })
    void shouldAcceptSurroundingWhitespace(final String expression) {

        assertThat(CronSyntax.validate("  " + expression + "  ")).isNull();
    }
}

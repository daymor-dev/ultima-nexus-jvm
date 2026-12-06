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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the template filler the Kotlin emitter writes through.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TemplatesTest {

    /** A template with two holes. */
    private static final String TWO_HOLES = "%s and %s";

    @Test
    void shouldFillHolesInOrder() {

        assertThat(Templates.fill(TWO_HOLES, "a", 2)).isEqualTo("a and 2");
    }

    @Test
    void shouldKeepLineBreakAsWrittenOnEveryPlatform() {

        assertThat(Templates.fill("%s\n%s", "a", "b")).isEqualTo("a\nb");
    }

    @Test
    void shouldLeaveHoleWithoutValueAsItIs() {

        assertThat(Templates.fill(TWO_HOLES, "a")).isEqualTo("a and %s");
    }

    @Test
    void shouldNotReadHoleInsideValue() {

        assertThat(Templates.fill("%s then %s", "%s", "b")).isEqualTo("%s then b");
    }
}

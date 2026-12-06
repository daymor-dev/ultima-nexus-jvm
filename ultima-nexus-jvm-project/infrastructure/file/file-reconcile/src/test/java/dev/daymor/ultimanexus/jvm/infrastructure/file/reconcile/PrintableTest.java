/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link Printable}: a stored key can never forge a report line or a JSON structure.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PrintableTest {

    /** A name with ordinary non-ASCII characters. */
    private static final String ACCENTED = "2026/10/musique-été.mp3";

    /** The next-line control character of the C1 range. */
    private static final String NEXT_LINE = Character.toString(0x85);

    /** The Unicode line separator. */
    private static final String LINE_SEPARATOR = Character.toString(0x2028);

    /** The Unicode paragraph separator. */
    private static final String PARAGRAPH_SEPARATOR = Character.toString(0x2029);

    @Test
    void lineKeepsOrdinaryTextIncludingNonAscii() {

        assertThat(Printable.line(ACCENTED)).isEqualTo(ACCENTED);
    }

    @Test
    void lineEscapesNewlinesAndTerminalControls() {

        assertThat(Printable.line("a\nb\r\033[31mred\177" + NEXT_LINE))
            .isEqualTo("a\\u000ab\\u000d\\u001b[31mred\\u007f\\u0085");
        assertThat(Printable.line("x" + LINE_SEPARATOR + "y" + PARAGRAPH_SEPARATOR)).isEqualTo("x\\u2028y\\u2029");
    }

    @Test
    void jsonQuotesAndEscapes() {

        assertThat(Printable.json("a\"b\\c\n")).isEqualTo("\"a\\\"b\\\\c\\u000a\"");
        assertThat(Printable.json(null)).isEqualTo("null");
        assertThat(Printable.json("plain")).isEqualTo("\"plain\"");
    }
}

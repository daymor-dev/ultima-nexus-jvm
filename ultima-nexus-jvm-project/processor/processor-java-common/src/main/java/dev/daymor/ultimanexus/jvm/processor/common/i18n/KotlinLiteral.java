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

import java.util.Map;

/**
 * Writes text as a Kotlin string literal.
 *
 * @author Malcolm Rozé
 * @see    KmpTranslationEmitter
 * @since  0.9.0
 */
final class KotlinLiteral {

    /** The characters Kotlin reads specially inside a string, and what to write instead. */
    private static final Map<Character, String> ESCAPES = Map.of('\\', "\\\\", '"', "\\\"", '$', "\\$", '\n', "\\n",
        '\r', "\\r", '\t', "\\t", ' ', "\\u2028", ' ', "\\u2029");

    /** The zeros that pad an escape to four hexadecimal digits. */
    private static final String UNICODE_PAD = "0000";

    private KotlinLiteral() {

        // Not instantiable
    }

    /**
     * A Kotlin string literal.
     *
     * @param  text the text.
     * @return      the text in double quotes with every character Kotlin would read specially escaped.
     */
    static String of(final String text) {

        final StringBuilder out = new StringBuilder(text.length() + 2).append('"');

        for (final char c: text.toCharArray()) {

            final String escaped = ESCAPES.get(c);

            if (escaped != null) {

                out.append(escaped);
            } else if (Character.isISOControl(c)) {

                final String hex = Integer.toHexString(c);

                out.append("\\u").append(UNICODE_PAD, hex.length(), UNICODE_PAD.length()).append(hex);
            } else {

                out.append(c);
            }
        }

        return out.append('"').toString();
    }
}

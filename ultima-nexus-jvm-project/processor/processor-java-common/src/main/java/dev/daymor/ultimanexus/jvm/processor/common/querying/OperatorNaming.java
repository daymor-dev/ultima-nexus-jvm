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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

/**
 * Naming helpers for query operator labels — turns
 * {@code SCREAMING_SNAKE} operator names into
 * {@code PascalCase} component-suffix and method-name fragments
 * shared by every typed-record / specifications-utility
 * generator.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class OperatorNaming {

    /** Underscore separator in operator labels. */
    private static final char UNDERSCORE = '_';

    private OperatorNaming() {

        // Not instantiable
    }

    /**
     * Converts a {@code SCREAMING_SNAKE} operator name to
     * {@code PascalCase} (for example {@code IS_NULL} →
     * {@code IsNull}, {@code STARTS_WITH} → {@code StartsWith}).
     *
     * @param  operatorName the operator label.
     * @return              the pascal-cased component-name suffix.
     */
    public static String pascal(final String operatorName) {

        final StringBuilder out = new StringBuilder(operatorName.length());
        boolean capitaliseNext = true;

        for (int idx = 0; idx < operatorName.length(); idx++) {

            final char chr = operatorName.charAt(idx);

            if (chr == UNDERSCORE) {

                capitaliseNext = true;
                continue;
            }

            if (capitaliseNext) {

                out.append(Character.toUpperCase(chr));
                capitaliseNext = false;
            } else {

                out.append(Character.toLowerCase(chr));
            }
        }
        return out.toString();
    }
}

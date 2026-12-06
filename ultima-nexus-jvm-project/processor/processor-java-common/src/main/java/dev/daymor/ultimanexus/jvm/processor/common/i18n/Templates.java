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

/**
 * Fills the {@code %s} holes of a template, in order.
 *
 * <p>
 * Not {@code String.format}: the templates are Kotlin source with {@code \n} line breaks that must be the same on every
 * machine, and a format string with {@code \n} is what the platform-newline rule of {@code %n} warns against.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    KmpTranslationEmitter
 * @since  0.9.0
 */
final class Templates {

    /** The hole a value goes into. */
    private static final String HOLE = "%s";

    private Templates() {

        // Not instantiable
    }

    /**
     * Fills the holes of a template.
     *
     * @param  template text with {@code %s} holes.
     * @param  values   what goes into each hole, in order, written with {@code String.valueOf}.
     * @return          the text with the holes filled; a hole with no value is left as it is.
     */
    static String fill(final String template, final Object... values) {

        final StringBuilder out = new StringBuilder(template.length());
        int from = 0;

        for (final Object value: values) {

            final int hole = template.indexOf(HOLE, from);

            if (hole < 0) {

                break;
            }
            out.append(template, from, hole).append(value);
            from = hole + HOLE.length();
        }

        return out.append(template, from, template.length()).toString();
    }
}

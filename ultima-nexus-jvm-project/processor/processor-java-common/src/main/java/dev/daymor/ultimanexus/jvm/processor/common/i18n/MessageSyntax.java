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

import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/**
 * The placeholder syntax a message may use.
 *
 * <p>
 * The subset of {@code java.text.MessageFormat} that the server and the multiplatform runtime read identically:
 * {@code {0}}, {@code {1}}, ... and the doubled apostrophe. Anything else is reported at build time rather than shown
 * differently on two surfaces.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TranslationAudit
 * @since  0.9.0
 */
public final class MessageSyntax {

    /** A numbered placeholder. */
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\d+)}");

    /** A doubled apostrophe, which is one literal apostrophe. */
    private static final String ESCAPED_APOSTROPHE = "''";

    private MessageSyntax() {

        // Not instantiable
    }

    /**
     * The placeholder numbers a message uses.
     *
     * @param  message the message.
     * @return         the numbers, as written.
     */
    public static Set<String> placeholders(final String message) {

        final Set<String> found = new TreeSet<>();
        final Matcher matcher = PLACEHOLDER.matcher(message);

        while (matcher.find()) {

            found.add(matcher.group(1));
        }

        return found;
    }

    /**
     * What is wrong with a message's placeholder syntax.
     *
     * @param  message the message.
     * @return         the problem, or {@code null} when the message is fine.
     */
    public static @Nullable String problem(final String message) {

        final String stripped = message.replace(ESCAPED_APOSTROPHE, "");
        final boolean placeholder = PLACEHOLDER.matcher(stripped).find();

        if (PLACEHOLDER.matcher(stripped).replaceAll("").indexOf('{') >= 0) {

            return "has a '{' that is not a {0}-style placeholder (typed placeholders are not supported)";
        }

        if (placeholder && stripped.indexOf('\'') >= 0) {

            return "has a lone apostrophe in a message with a placeholder; MessageFormat reads it as quoted text,"
                + " so write it twice";
        }

        return null;
    }
}

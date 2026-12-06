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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Renders a Kotlin template of the application shell.
 *
 * <p>
 * A template is a Kotlin file with three additions. {@code {{name}}} is replaced by a value. A line holding only
 * {@code %if flag} keeps the lines up to the matching {@code %end} when the flag is true. A line holding only
 * {@code %each list} repeats the lines up to the matching {@code %end} once per item of the list, each item's own
 * values taking precedence. A name that has no value is an error, so a template and its caller cannot drift apart
 * silently.
 * </p>
 *
 * {@snippet :
 *
 * String kotlin = ShellTemplate.render("app.kt.tpl", Map.of("name", "Tickets", "auth", false));
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeShellGenerator
 * @since  0.9.0
 */
final class ShellTemplate {

    /** The template syntax element DIRECTORY. */
    private static final String DIRECTORY = "/dev/daymor/ultimanexus/jvm/processor/java/spring/stack/shell/";

    /** The template syntax element IF. */
    private static final String IF = "%if ";

    /** The template syntax element EACH. */
    private static final String EACH = "%each ";

    /** The template syntax element END. */
    private static final String END = "%end";

    /** The template syntax element VARIABLE. */
    private static final Pattern VARIABLE = Pattern.compile("\\{\\{([A-Za-z]+)}}");

    private ShellTemplate() {

        // Not instantiable
    }

    /**
     * Renders a template.
     *
     * @param  template the template's file name.
     * @param  values   the values: text, flags and lists of items.
     * @return          the Kotlin source.
     */
    static String render(final String template, final Map<String, Object> values) {

        final List<String> lines = read(template);
        final StringBuilder out = new StringBuilder();
        final int end = emit(lines, 0, values, true, out);

        if (end != lines.size()) {

            throw new IllegalStateException("Unbalanced %end in " + template);
        }
        return out.toString();
    }

    private static int emit(
        final List<String> lines, final int from, final Map<String, Object> values, final boolean active,
        final StringBuilder out) {

        int index = from;

        while (index < lines.size()) {

            final String line = lines.get(index);
            final String directive = line.strip();

            if (END.equals(directive)) {

                return index;
            }

            if (directive.startsWith(IF)) {

                index = emit(lines, index + 1, values, active && flag(values, directive.substring(IF.length())), out);
            } else if (directive.startsWith(EACH)) {

                index = repeat(lines, index, values, active, out);
            } else if (active) {

                out.append(substitute(line, values)).append('\n');
            }
            index++;
        }
        return index;
    }

    private static int repeat(
        final List<String> lines, final int at, final Map<String, Object> values, final boolean active,
        final StringBuilder out) {

        final String name = lines.get(at).strip().substring(EACH.length());
        final Object items = values.get(name);

        if (!(items instanceof List<?> list)) {

            throw new IllegalStateException("No list named " + name);
        }
        int end = emit(lines, at + 1, values, false, new StringBuilder());

        if (active) {

            for (final Object item: list) {

                end = emit(lines, at + 1, scoped(values, item), true, out);
            }
        }
        return end;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> scoped(final Map<String, Object> values, final Object item) {

        final Map<String, Object> scope = new HashMap<>(values);

        scope.putAll((Map<String, Object>) item);
        return scope;
    }

    private static boolean flag(final Map<String, Object> values, final String name) {

        final Object value = values.get(name.strip());

        if (!(value instanceof Boolean flag)) {

            throw new IllegalStateException("No flag named " + name);
        }
        return flag;
    }

    private static String substitute(final String line, final Map<String, Object> values) {

        final Matcher matcher = VARIABLE.matcher(line);
        final StringBuilder out = new StringBuilder();

        while (matcher.find()) {

            final Object value = values.get(matcher.group(1));

            if (!(value instanceof String text)) {

                throw new IllegalStateException("No value named " + matcher.group(1));
            }
            matcher.appendReplacement(out, Matcher.quoteReplacement(text));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private static List<String> read(final String template) {

        try (InputStream stream = ShellTemplate.class.getResourceAsStream(DIRECTORY + template)) {

            if (stream == null) {

                throw new IllegalStateException("Missing template " + template);
            }
            final List<String> lines
                = new ArrayList<>(List.of(new String(stream.readAllBytes(), StandardCharsets.UTF_8).split("\n", -1)));

            lines.removeLast();
            return lines;
        } catch (final IOException e) {

            throw new UncheckedIOException("Cannot read template " + template, e);
        }
    }
}

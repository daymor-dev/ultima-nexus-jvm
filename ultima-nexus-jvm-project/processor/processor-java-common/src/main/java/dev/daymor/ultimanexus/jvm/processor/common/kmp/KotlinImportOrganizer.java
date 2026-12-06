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

package dev.daymor.ultimanexus.jvm.processor.common.kmp;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns the fully-qualified type names a generated Kotlin source spells out into imports.
 *
 * <p>
 * The multiplatform generators render every type by its qualified name — the only spelling that is correct
 * without knowing what else the file names — and this is the one place that makes the result read like hand-written
 * Kotlin, as JavaPoet does for the Java generators. Each qualified type name in code (never in a comment or a
 * string) becomes its simple name plus an import; a name in the file's own package or in one Kotlin imports by
 * default needs no import at all. A simple name another type already answers to — an existing import, a type the
 * file declares, a name the file already uses unqualified — keeps its qualified spelling, because importing a second
 * type under it would change what the existing references mean.
 * </p>
 *
 * <p>
 * The header is normalized on the way: the package line, one blank line, the imports in order and one blank line —
 * whatever indentation or spacing the templates that produced it left behind.
 * </p>
 *
 * {@snippet :
 *
 * final String organized
 *     = KotlinImportOrganizer.organize("""
 *                                      package com.example.dto
 *
 *                                      public data class OrderDto(val customer: com.example.client.CustomerRef? = null)
 *                                      """);
 * }
 *
 * @author Malcolm Rozé
 * @see    KmpOutput
 * @since  0.9.0
 */
public final class KotlinImportOrganizer {

    /** The package declaration a generated file opens with. */
    private static final Pattern PACKAGE_LINE = Pattern.compile("\\A\\s*package\\s+([\\w.]+)[ \\t]*\\R");

    /**
     * A type named by its package: two or more lower-case segments, then the capitalised type. Not preceded by a
     * dot or an identifier character, so the tail of a longer chain is never taken for a package.
     */
    private static final Pattern QUALIFIED_TYPE = Pattern.compile("(?<![\\w.$`])((?:[a-z_]\\w*\\.){2,})([A-Z]\\w*)");

    /** A capitalised name used on its own — a type the file already refers to without qualifying it. */
    private static final Pattern UNQUALIFIED_TYPE = Pattern.compile("(?<![\\w.$`])[A-Z]\\w*");

    /** The keyword an import line starts with. */
    private static final String IMPORT = "import ";

    /** The separator between an import and the alias it is given. */
    private static final String ALIAS = " as ";

    /** The line break every generated file uses, whatever the platform building it. */
    private static final char NEWLINE = '\n';

    private KotlinImportOrganizer() {

        // Not instantiable
    }

    /**
     * Imports the qualified type names a Kotlin source spells out.
     *
     * @param  source the rendered source; one without a package declaration is returned unchanged.
     * @return        the source with its qualified type names imported and its header normalized.
     */
    public static String organize(final String source) {

        final Matcher packageLine = PACKAGE_LINE.matcher(source);

        if (!packageLine.find()) {

            return source;
        }
        final Header header = Header.parse(packageLine.group(1), source.substring(packageLine.end()));
        final boolean[] code = KotlinCode.mask(header.body());
        final Map<String, String> claims = claims(header.imports(), header.body(), code);
        final String body = qualifyingOnlyCollisions(header, code, claims);

        return render(header, body);
    }

    /**
     * The simple names already taken, and by what: an existing import by its type, and a name used unqualified or
     * declared by the file by nothing this organizer may shadow.
     *
     * @param  imports the file's existing imports.
     * @param  body    the source after the imports.
     * @param  code    which characters of the body are code.
     * @return         each taken simple name, with the qualified name it stands for or an empty string when unknown.
     */
    private static Map<String, String> claims(final Set<String> imports, final String body, final boolean... code) {

        final Map<String, String> claims = new HashMap<>();

        for (final String imported: imports) {

            final int alias = imported.indexOf(ALIAS);

            if (alias < 0) {

                claims.put(simpleName(imported), imported);
            } else {

                claims.put(imported.substring(alias + ALIAS.length()).strip(), imported.substring(0, alias));
            }
        }
        final Matcher unqualified = UNQUALIFIED_TYPE.matcher(body);

        while (unqualified.find()) {

            if (code[unqualified.start()]) {

                claims.putIfAbsent(unqualified.group(), "");
            }
        }

        return claims;
    }

    /**
     * Rewrites each qualified type name to its simple name wherever that is unambiguous, recording the imports it
     * takes.
     *
     * @param  header the parsed header, whose imports gain the ones added.
     * @param  code   which characters of the body are code.
     * @param  claims the simple names already taken; the names imported here are added to it.
     * @return        the rewritten body.
     */
    private static
        String qualifyingOnlyCollisions(final Header header, final boolean[] code, final Map<String, String> claims) {

        final Matcher qualified = QUALIFIED_TYPE.matcher(header.body());
        final Map<String, String> spelled = new HashMap<>();
        final StringBuilder body = new StringBuilder(header.body().length());

        while (qualified.find()) {

            String replacement = qualified.group();

            if (code[qualified.start()]) {

                final String packageName = qualified.group(1).substring(0, qualified.group(1).length() - 1);
                final String name = qualified.group(2);
                replacement = spelled.computeIfAbsent(packageName + '.' + name,
                    typeName -> spelling(header, claims, packageName, name));
            }
            qualified.appendReplacement(body, Matcher.quoteReplacement(replacement));
        }
        qualified.appendTail(body);

        return body.toString();
    }

    /**
     * How one qualified type name is spelled: simply when the name is free or already means that type, importing
     * it when it needs an import, qualified otherwise.
     *
     * @param  header      the parsed header, whose imports gain the one this adds.
     * @param  claims      the simple names already taken.
     * @param  packageName the type's package.
     * @param  name        the type's simple name.
     * @return             the spelling to write.
     */
    private static String spelling(
        final Header header, final Map<String, String> claims, final String packageName, final String name) {

        final String typeName = packageName + '.' + name;
        final String claimed = claims.get(name);

        if (typeName.equals(claimed)) {

            return name;
        }
        final boolean implicit
            = packageName.equals(header.packageName()) || KotlinTypeNames.isDefaultImported(packageName);

        if (claimed == null) {

            claims.put(name, typeName);

            if (!implicit) {

                header.imports().add(typeName);
            }
            return name;
        }
        return typeName;
    }

    private static String render(final Header header, final String body) {

        final StringBuilder rendered
            = new StringBuilder("package ").append(header.packageName()).append(NEWLINE).append(NEWLINE);

        if (!header.imports().isEmpty()) {

            for (final String imported: new TreeSet<>(header.imports())) {

                rendered.append(IMPORT).append(imported).append(NEWLINE);
            }
            rendered.append(NEWLINE);
        }

        return rendered.append(body).toString();
    }

    private static String simpleName(final String typeName) {

        return typeName.substring(typeName.lastIndexOf('.') + 1);
    }

    /**
     * A generated file split into its package, its imports and everything after them.
     *
     * @param packageName the declared package.
     * @param imports     the imported names, without the keyword; mutable, so the organizer can add to it.
     * @param body        the source after the imports, starting at its first non-blank line.
     */
    private record Header(String packageName, Set<String> imports, String body) {

        /**
         * Splits the source that follows the package line.
         *
         * @param  packageName the declared package.
         * @param  rest        the source after the package line.
         * @return             the split file.
         */
        static Header parse(final String packageName, final String rest) {

            final Set<String> imports = new LinkedHashSet<>();
            int lineStart = 0;

            while (lineStart < rest.length()) {

                final int lineEnd = lineEnd(rest, lineStart);
                final String line = rest.substring(lineStart, lineEnd).strip();

                if (line.startsWith(IMPORT)) {

                    imports.add(line.substring(IMPORT.length()).strip());
                } else if (!line.isEmpty()) {

                    break;
                }
                lineStart = Math.min(rest.length(), lineEnd + 1);
            }

            return new Header(packageName, imports, rest.substring(lineStart));
        }

        private static int lineEnd(final String text, final int from) {

            final int newline = text.indexOf(NEWLINE, from);

            if (newline < 0) {

                return text.length();
            }
            return newline;
        }
    }
}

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

package dev.daymor.ultimanexus.jvm.processor.common.projection;

import java.util.Locale;

/**
 * Derives the REST path segments a projection record contributes
 * to its entity's collection and by-id surfaces.
 *
 * <p>
 * The rule: strip the leading entity name from the projection's
 * simple name to obtain the <em>view name</em> (falling back to
 * the whole simple name when it does not start with the entity
 * name), kebab-case the view name ({@code WithCompany} →
 * {@code with-company}); the by-id segment is that kebab name and
 * the collection segment is its minimal English plural
 * ({@code summary} → {@code summaries}, {@code detail} →
 * {@code details}, {@code with-company} → {@code with-companies}).
 * No inflection library is pulled in — the pluraliser handles
 * {@code -y} → {@code -ies}, the {@code -s}/{@code -x}/{@code -ch}/
 * {@code -sh} → {@code +es} endings, and otherwise appends
 * {@code s}.
 * </p>
 *
 * {@snippet :
 *
 * String collection = ProjectionEndpointNaming.collectionSegment("CompanySummary", "Company"); // "summaries"
 *
 * String byId = ProjectionEndpointNaming.byIdSegment("CompanySummary", "Company");        // "summary"
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ProjectionEndpointNaming {

    private ProjectionEndpointNaming() {

        // Not instantiable
    }

    /**
     * Returns the collection-endpoint path segment for a
     * projection record — the kebab-cased view name, pluralised.
     *
     * @param  projectionSimpleName the projection record's simple
     *                              name
     * @param  entitySimpleName     the source entity's simple name
     * @return                      the collection path segment
     */
    public static String collectionSegment(final String projectionSimpleName, final String entitySimpleName) {

        return pluralise(byIdSegment(projectionSimpleName, entitySimpleName));
    }

    /**
     * Returns the by-id-endpoint path segment for a projection
     * record — the kebab-cased view name, singular.
     *
     * @param  projectionSimpleName the projection record's simple
     *                              name
     * @param  entitySimpleName     the source entity's simple name
     * @return                      the by-id path segment
     */
    public static String byIdSegment(final String projectionSimpleName, final String entitySimpleName) {

        String viewName = stripPrefix(projectionSimpleName, entitySimpleName);

        if (viewName.isEmpty()) {

            viewName = projectionSimpleName;
        }
        return kebabCase(viewName);
    }

    private static String stripPrefix(final String value, final String prefix) {

        if (value.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT))
            && value.length() > prefix.length()) {

            return value.substring(prefix.length());
        }
        return value;
    }

    private static String kebabCase(final String value) {

        final StringBuilder result = new StringBuilder(value.length() + 4);

        for (int i = 0; i < value.length(); i++) {

            final char ch = value.charAt(i);

            if (Character.isUpperCase(ch)) {

                if (i > 0) {

                    result.append('-');
                }
                result.append(Character.toLowerCase(ch));
            } else {

                result.append(ch);
            }
        }
        return result.toString();
    }

    private static String pluralise(final String value) {

        if (value.endsWith("y") && value.length() > 1 && !isVowel(value.charAt(value.length() - 2))) {

            return value.substring(0, value.length() - 1) + "ies";
        }

        if (value.endsWith("s") || value.endsWith("x") || value.endsWith("ch") || value.endsWith("sh")) {

            return value + "es";
        }
        return value + 's';
    }

    private static boolean isVowel(final char ch) {

        return "aeiou".indexOf(Character.toLowerCase(ch)) >= 0;
    }
}

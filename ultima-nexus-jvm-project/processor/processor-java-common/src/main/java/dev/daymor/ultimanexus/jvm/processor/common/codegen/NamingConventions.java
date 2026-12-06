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

package dev.daymor.ultimanexus.jvm.processor.common.codegen;

import java.util.Locale;
import java.util.Map;

/**
 * Naming convention utilities for code generation.
 *
 * <p>
 * Provides conversions between PascalCase class names and the
 * various naming conventions needed for generated code: snake_case
 * for database table names, kebab-case for URL paths, and
 * pluralized forms for REST resource paths.
 * </p>
 *
 * {@snippet :
 *
 * String table = NamingConventions.toSnakeCase("ProductCategory");
 * // "product_category"
 *
 * String path = NamingConventions.toRestPath("ProductCategory");
 * // "/product-categories"
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class NamingConventions {

    /** The suffix every join-table key column carries. */
    private static final String JOIN_COLUMN_SUFFIX = "_id";

    /**
     * Common irregular plurals used by {@link #pluralize(String)}.
     */
    private static final Map<String, String> IRREGULARS
        = Map.of("person", "people", "child", "children", "man", "men", "woman", "women", "mouse", "mice", "goose",
            "geese", "tooth", "teeth", "foot", "feet", "ox", "oxen", "datum", "data");

    private NamingConventions() {}

    /**
     * Converts a PascalCase or camelCase name to snake_case.
     *
     * {@snippet :
     * NamingConventions.toSnakeCase("CompanyName");     // "company_name"
     * NamingConventions.toSnakeCase("Company");         // "company"
     * NamingConventions.toSnakeCase("HTTPSConnection"); // "h_t_t_p_s_connection"
     * }
     *
     * @param  name the PascalCase or camelCase name
     * @return      the snake_case equivalent
     */
    public static String toSnakeCase(final String name) {

        final StringBuilder result = new StringBuilder();

        for (int i = 0; i < name.length(); i++) {

            final char ch = name.charAt(i);

            if (Character.isUpperCase(ch) && i > 0) {

                result.append('_');
            }
            result.append(Character.toLowerCase(ch));
        }
        return result.toString();
    }

    /**
     * Converts a PascalCase or camelCase name to kebab-case.
     *
     * {@snippet :
     * NamingConventions.toKebabCase("ProductCategory"); // "product-category"
     * NamingConventions.toKebabCase("Company");         // "company"
     * }
     *
     * @param  name the PascalCase or camelCase name
     * @return      the kebab-case equivalent
     */
    public static String toKebabCase(final String name) {

        final StringBuilder result = new StringBuilder();

        for (int i = 0; i < name.length(); i++) {

            final char ch = name.charAt(i);

            if (Character.isUpperCase(ch) && i > 0) {

                result.append('-');
            }
            result.append(Character.toLowerCase(ch));
        }
        return result.toString();
    }

    /**
     * Applies simple English pluralization rules to a lowercase word.
     *
     * <p>
     * Handles common suffixes ({@code -y}, {@code -s}, {@code -sh},
     * {@code -ch}, {@code -x}, {@code -z}), irregular forms, and
     * the default {@code -s} suffix.
     * </p>
     *
     * {@snippet :
     * NamingConventions.pluralize("company");  // "companies"
     * NamingConventions.pluralize("address");  // "addresses"
     * NamingConventions.pluralize("category"); // "categories"
     * NamingConventions.pluralize("person");   // "people"
     * NamingConventions.pluralize("bus");      // "buses"
     * }
     *
     * @param  word the singular lowercase word
     * @return      the pluralized form
     */
    public static String pluralize(final String word) {

        if (word.isEmpty()) {

            return word;
        }

        final String lower = word.toLowerCase(Locale.ROOT);
        final String irregular = IRREGULARS.get(lower);

        if (irregular != null) {

            return irregular;
        }
        return applyRegularPluralization(lower);
    }

    private static String applyRegularPluralization(final String lower) {

        final String result;

        if (lower.endsWith(
            "s") || lower.endsWith("sh") || lower.endsWith("ch") || lower.endsWith("x") || lower.endsWith("z")) {

            result = lower + "es";
        } else if (lower.endsWith("y") && lower.length() > 1 && !isVowel(lower.charAt(lower.length() - 2))) {

            result = lower.substring(0, lower.length() - 1) + "ies";
        } else {

            result = lower + "s";
        }
        return result;
    }

    /**
     * Derives a REST resource path from a PascalCase class name.
     *
     * <p>
     * Converts to kebab-case, pluralizes the last segment, and
     * prepends a {@code /} prefix.
     * </p>
     *
     * {@snippet :
     * NamingConventions.toRestPath("Company");         // "/companies"
     * NamingConventions.toRestPath("ProductCategory"); // "/product-categories"
     * NamingConventions.toRestPath("Address");         // "/addresses"
     * }
     *
     * @param  className the PascalCase class name
     * @return           the REST resource path
     */
    public static String toRestPath(final String className) {

        final String kebab = toKebabCase(className);
        final int lastDash = kebab.lastIndexOf('-');

        final String pluralized;

        if (lastDash < 0) {

            pluralized = pluralize(kebab);
        } else {

            pluralized = kebab.substring(0, lastDash + 1) + pluralize(kebab.substring(lastDash + 1));
        }

        return "/" + pluralized;
    }

    /**
     * Derives the camelCase name of a collection of the given type.
     *
     * <p>
     * The camelCase peer of {@link #toRestPath(String)}: only the last word is pluralized, so the
     * word boundaries a class name carries survive into the field name. Lowercasing the whole name
     * before pluralizing would lose them and defeat the {@code y -> ies} rule, which can only see
     * the final word.
     * </p>
     *
     * {@snippet :
     * NamingConventions.toCollectionFieldName("Company");       // "companies"
     * NamingConventions.toCollectionFieldName("PlaylistEntry"); // "playlistEntries"
     * NamingConventions.toCollectionFieldName("PlayEvent");     // "playEvents"
     * }
     *
     * @param  className the PascalCase class name
     * @return           the camelCase name of a collection of that type
     */
    public static String toCollectionFieldName(final String className) {

        if (className.isEmpty()) {

            return className;
        }

        final String kebab = toKebabCase(className);
        final int lastDash = kebab.lastIndexOf('-');

        if (lastDash < 0) {

            return pluralize(kebab);
        }
        final String head = kebab.substring(0, lastDash);
        final String plural = pluralize(kebab.substring(lastDash + 1));

        return decapitalize(toPascalFromKebab(head)) + capitalize(plural);
    }

    private static String toPascalFromKebab(final String kebab) {

        final StringBuilder result = new StringBuilder(kebab.length());

        for (final String segment: kebab.split("-")) {

            if (!segment.isEmpty()) {

                result.append(capitalize(segment));
            }
        }
        return result.toString();
    }

    /**
     * Converts the first character of a name to lowercase.
     *
     * {@snippet :
     * NamingConventions.decapitalize("CompanyService"); // "companyService"
     * NamingConventions.decapitalize("A");              // "a"
     * NamingConventions.decapitalize("");               // ""
     * }
     *
     * @param  name the name to decapitalize
     * @return      the name with its first character lowercased
     */
    public static String decapitalize(final String name) {

        if (name.isEmpty()) {

            return name;
        }
        return Character.toLowerCase(name.charAt(0)) + name.substring(1);
    }

    /**
     * Converts the first character of a name to uppercase.
     *
     * {@snippet :
     * NamingConventions.capitalize("companyId"); // "CompanyId"
     * NamingConventions.capitalize("a");         // "A"
     * NamingConventions.capitalize("");          // ""
     * }
     *
     * @param  name the name to capitalize
     * @return      the name with its first character uppercased
     */
    public static String capitalize(final String name) {

        if (name.isEmpty()) {

            return name;
        }
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    /**
     * Strips generic type parameters from a type name string.
     *
     * {@snippet :
     * NamingConventions.stripGenerics("List<String>");       // "List"
     * NamingConventions.stripGenerics("com.example.Foo");    // "com.example.Foo"
     * NamingConventions.stripGenerics("Map<K, V>");          // "Map"
     * }
     *
     * @param  typeName the type name possibly containing generics
     * @return          the type name without generic parameters
     */
    public static String stripGenerics(final String typeName) {

        final int angle = typeName.indexOf('<');

        if (angle >= 0) {

            return typeName.substring(0, angle);
        }
        return typeName;
    }

    /**
     * Returns the table linking two entities of a many-to-many
     * relationship: {@code <owner>_<target>} in snake case.
     *
     * <p>
     * The entity mapping and the migration both name the link table
     * through this method, so the schema always has the table the mapping
     * reads — whether the link is a generated join entity or a direct
     * {@code @JoinTable}.
     * </p>
     *
     * {@snippet :
     * NamingConventions.joinTableName("Student", "Course"); // "student_course"
     * }
     *
     * @param  ownerSimpleName  the owning entity's simple name
     * @param  targetSimpleName the linked entity's simple name
     * @return                  the join table name
     */
    public static String joinTableName(final String ownerSimpleName, final String targetSimpleName) {

        return toSnakeCase(ownerSimpleName) + '_' + toSnakeCase(targetSimpleName);
    }

    /**
     * Returns the join-table column referencing one entity:
     * {@code <entity>_id} in snake case.
     *
     * {@snippet :
     * NamingConventions.joinColumnName("Student"); // "student_id"
     * }
     *
     * @param  entitySimpleName the referenced entity's simple name
     * @return                  the join column name
     */
    public static String joinColumnName(final String entitySimpleName) {

        return toSnakeCase(entitySimpleName) + JOIN_COLUMN_SUFFIX;
    }

    private static boolean isVowel(final char ch) {

        return "aeiou".indexOf(ch) >= 0;
    }
}

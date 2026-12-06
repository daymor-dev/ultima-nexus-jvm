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

package dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck;

import java.util.Locale;

/**
 * The names the persistence provider resolves into the database under
 * Spring Boot's default physical naming strategy.
 *
 * <p>
 * An underscore goes between a lower-case letter or digit and an upper-case
 * letter followed by a lower-case letter or digit, a dot becomes an
 * underscore, and the result is lower-cased — {@code searchVector} is
 * {@code search_vector}, {@code CompanyEntity} is {@code company_entity}, and
 * {@code parentURL} stays {@code parenturl}. The strategy applies to declared
 * names as well as derived ones; a quoted name is kept as written.
 * </p>
 *
 * {@snippet :
 *
 * String column = PhysicalNames.physical("unitPrice"); // "unit_price"
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PhysicalNames {

    /** The word separator of a physical name. */
    private static final char UNDERSCORE = '_';

    private PhysicalNames() {

        // Not instantiable
    }

    /**
     * Returns a name the way the provider resolves it into the database.
     *
     * @param  name the logical name, as declared or derived.
     * @return      the physical name.
     */
    static String physical(final String name) {

        if (name.isEmpty() || name.charAt(0) == '`' || name.charAt(0) == '"') {

            return name;
        }
        final StringBuilder builder = new StringBuilder(name.replace('.', UNDERSCORE));
        int position = 1;

        while (position < builder.length() - 1) {

            if (isUnderscoreRequired(builder.charAt(position - 1), builder.charAt(position),
                builder.charAt(position + 1))) {

                builder.insert(position, UNDERSCORE);
                position++;
            }
            position++;
        }
        return builder.toString().toLowerCase(Locale.ROOT);
    }

    private static boolean isUnderscoreRequired(final char before, final char current, final char after) {

        return (Character.isLowerCase(before) || Character.isDigit(before))
            && Character.isUpperCase(current)
            && (Character.isLowerCase(after) || Character.isDigit(after));
    }
}

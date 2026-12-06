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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

/**
 * Quotes a table or column name for the statements the relational
 * backends compose themselves.
 *
 * <p>
 * Every name quoted here comes from the mapping metadata, never from the
 * request; quoting keeps it exactly as the mapping spells it and doubles any
 * embedded quote, so the name can never end the identifier early.
 * </p>
 *
 * {@snippet :
 *
 * String table = SqlIdentifiers.quoted(mapped.getTableName().getReference()); // "conditional_token"
 * }
 *
 * @author Malcolm Rozé
 * @see    FullTextSearch
 * @since  0.9.0
 */
public final class SqlIdentifiers {

    private SqlIdentifiers() {

        // Not instantiable
    }

    /**
     * Returns the identifier as a quoted SQL identifier.
     *
     * @param  identifier the mapped table or column name.
     * @return            the quoted identifier.
     */
    public static String quoted(final String identifier) {

        return '"' + identifier.replace("\"", "\"\"") + '"';
    }
}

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

import java.util.Map;

import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

/**
 * The column type the persistence provider maps a Java attribute type to on
 * PostgreSQL when the mapping declares nothing more specific.
 *
 * <p>
 * These are the provider's defaults: text as {@code varchar(255)}, an
 * instant as a timestamp with its zone, a duration as its length in
 * nanoseconds ({@code numeric(21)}), a byte array as {@code bytea}. A type
 * outside the table has no default column — the provider refuses it unless
 * the mapping names a type — so it resolves to {@code null}.
 * </p>
 *
 * {@snippet :
 *
 * SchemaSnapshot.Column column = JavaColumnTypes.of(ClassName.get("java.time", "Instant"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JavaColumnTypes {

    /** The default width of a text column. */
    static final int DEFAULT_LENGTH = 255;

    /** The column of a text attribute, before its width is known. */
    static final String VARCHAR = "varchar";

    /** The column of an integer attribute. */
    private static final SchemaSnapshot.Column INTEGER = column("integer", SqlTypeFamily.INTEGER);

    /** The column of a long attribute. */
    private static final SchemaSnapshot.Column BIGINT = column("bigint", SqlTypeFamily.BIGINT);

    /** The column of a short or byte attribute. */
    private static final SchemaSnapshot.Column SMALLINT = column("smallint", SqlTypeFamily.SMALLINT);

    /** The column of a boolean attribute. */
    private static final SchemaSnapshot.Column BOOLEAN = column("boolean", SqlTypeFamily.BOOLEAN);

    /** The column of a character attribute. */
    private static final SchemaSnapshot.Column CHARACTER = column("char(1)", SqlTypeFamily.CHARACTER);

    /** The column of a single-precision attribute. */
    private static final SchemaSnapshot.Column REAL = column("float(24)", SqlTypeFamily.FLOATING);

    /** The column of a double-precision attribute. */
    private static final SchemaSnapshot.Column DOUBLE = column("float(53)", SqlTypeFamily.FLOATING);

    /** The column of a zoned timestamp attribute. */
    private static final SchemaSnapshot.Column TIMESTAMP_WITH_ZONE
        = column("timestamp(6) with time zone", SqlTypeFamily.TIMESTAMP_WITH_ZONE);

    /** The column of a local timestamp attribute. */
    private static final SchemaSnapshot.Column TIMESTAMP = column("timestamp(6)", SqlTypeFamily.TIMESTAMP);

    /** The column of a date attribute. */
    private static final SchemaSnapshot.Column DATE = column("date", SqlTypeFamily.DATE);

    /** The column of a byte array. */
    private static final SchemaSnapshot.Column BYTES = column("bytea", SqlTypeFamily.BINARY);

    /** The column of an attribute stored as text. */
    private static final SchemaSnapshot.Column DEFAULT_TEXT
        = column(VARCHAR + '(' + DEFAULT_LENGTH + ')', SqlTypeFamily.TEXT);

    /** The default column of each attribute type, by canonical name. */
    private static final Map<String,
        SchemaSnapshot.Column> BY_TYPE = Map.ofEntries(Map.entry("java.lang.String", DEFAULT_TEXT),
            Map.entry("java.lang.Character", CHARACTER), Map.entry("char", CHARACTER),
            Map.entry("java.lang.Boolean", BOOLEAN), Map.entry(TypeName.BOOLEAN.toString(), BOOLEAN),
            Map.entry("java.lang.Byte", SMALLINT), Map.entry("byte", SMALLINT), Map.entry("java.lang.Short", SMALLINT),
            Map.entry("short", SMALLINT), Map.entry("java.lang.Integer", INTEGER), Map.entry("int", INTEGER),
            Map.entry("java.lang.Long", BIGINT), Map.entry("long", BIGINT), Map.entry("java.lang.Float", REAL),
            Map.entry("float", REAL), Map.entry("java.lang.Double", DOUBLE), Map.entry("double", DOUBLE),
            Map.entry("java.math.BigDecimal", column("numeric(38,2)", SqlTypeFamily.DECIMAL)),
            Map.entry("java.math.BigInteger", column("numeric(38,0)", SqlTypeFamily.DECIMAL)),
            Map.entry("java.time.LocalDate", DATE), Map.entry("java.sql.Date", DATE),
            Map.entry("java.time.LocalTime", column("time(6)", SqlTypeFamily.TIME)),
            Map.entry("java.time.OffsetTime", column("time(6) with time zone", SqlTypeFamily.TIME_WITH_ZONE)),
            Map.entry("java.time.LocalDateTime", TIMESTAMP), Map.entry("java.util.Date", TIMESTAMP),
            Map.entry("java.sql.Timestamp", TIMESTAMP), Map.entry("java.time.Instant", TIMESTAMP_WITH_ZONE),
            Map.entry("java.time.OffsetDateTime", TIMESTAMP_WITH_ZONE),
            Map.entry("java.time.ZonedDateTime", TIMESTAMP_WITH_ZONE),
            Map.entry("java.time.Duration", column("numeric(21)", SqlTypeFamily.DECIMAL)),
            Map.entry("java.util.UUID", column("uuid", SqlTypeFamily.UUID)), Map.entry("java.net.URI", DEFAULT_TEXT),
            Map.entry("java.net.URL", DEFAULT_TEXT), Map.entry("java.util.Locale", DEFAULT_TEXT),
            Map.entry("java.util.Currency", DEFAULT_TEXT), Map.entry("java.time.ZoneId", DEFAULT_TEXT));

    private JavaColumnTypes() {

        // Not instantiable
    }

    /**
     * Returns the default column of an attribute type.
     *
     * @param  type the attribute type.
     * @return      its column, or {@code null} when the provider has no
     *              default for it.
     */
    static SchemaSnapshot.@Nullable Column of(final TypeName type) {

        final TypeName plain = type.withoutAnnotations();

        if (plain instanceof final ArrayTypeName array && TypeName.BYTE.equals(array.componentType)) {

            return BYTES;
        }

        if (plain instanceof ParameterizedTypeName) {

            return null;
        }
        return BY_TYPE.get(nameOf(plain));
    }

    private static String nameOf(final TypeName type) {

        if (type instanceof final ClassName className) {

            return className.canonicalName();
        }
        return type.toString();
    }

    /**
     * Returns the column of a text attribute of a given width.
     *
     * @param  length the declared width.
     * @return        the column.
     */
    static SchemaSnapshot.Column text(final int length) {

        return column(VARCHAR + '(' + length + ')', SqlTypeFamily.TEXT);
    }

    /**
     * Returns a column the database neither generates nor requires a value
     * for.
     *
     * @param  declaredType the declared type.
     * @param  family       its family.
     * @return              the column.
     */
    static SchemaSnapshot.Column column(final String declaredType, final SqlTypeFamily family) {

        return new SchemaSnapshot.Column(declaredType, family, false, false);
    }
}

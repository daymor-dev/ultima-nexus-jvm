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

package dev.daymor.ultimanexus.jvm.processor.common.schemadoc;

import java.util.Locale;
import java.util.Map;

import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

/**
 * Maps a JavaPoet {@link TypeName} to a portable, database-agnostic
 * SQL type name suitable for schema documentation.
 *
 * <p>
 * The mapping targets the common subset understood by DBML's
 * visualisers and by the SQL dialects most developers read at a
 * glance ({@code uuid}, {@code varchar}, {@code bigint},
 * {@code boolean}, {@code timestamp}, {@code numeric}). Unknown
 * reference types fall back to their lower-cased simple name so the
 * output stays readable rather than empty.
 * </p>
 *
 * <p>
 * The same types feed the generated migrations, which PostgreSQL runs and
 * Hibernate then validates, so each temporal and binary type follows the
 * column Hibernate's PostgreSQL dialect expects for it: an {@code Instant}
 * is an absolute point in time and maps to {@code timestamptz}, exactly as
 * {@code OffsetDateTime} and {@code ZonedDateTime} do once Hibernate normalises
 * them to UTC; only the zone-less {@code LocalDateTime} and the legacy
 * {@code java.util.Date} / {@code java.sql.Timestamp} map to a bare
 * {@code timestamp}. A byte array is {@code bytea}, PostgreSQL's only binary
 * string type.
 * </p>
 *
 * {@snippet :
 *
 * String sql = SqlTypeMapper.toSqlType(TypeName.get(String.class)); // "varchar"
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SqlTypeMapper {

    /** Portable SQL type for textual data. */
    private static final String VARCHAR = "varchar";

    /** Portable SQL type for boolean data. */
    private static final String BOOLEAN = "boolean";

    /** Portable SQL type for small integers. */
    private static final String SMALLINT = "smallint";

    /** Portable SQL type for 32-bit integers. */
    private static final String INTEGER = "integer";

    /** Portable SQL type for 64-bit integers. */
    private static final String BIGINT = "bigint";

    /** Portable SQL type for single-precision floating point. */
    private static final String REAL = "real";

    /** Portable SQL type for double-precision floating point. */
    private static final String DOUBLE = "double precision";

    /** Portable SQL type for a single character. */
    private static final String CHAR = "char";

    /** Portable SQL type for arbitrary-precision numbers. */
    private static final String NUMERIC = "numeric";

    /** Portable SQL type for a local timestamp. */
    private static final String TIMESTAMP = "timestamp";

    /** Portable SQL type for a zoned timestamp. */
    private static final String TIMESTAMPTZ = "timestamptz";

    /** Suffix appended to render an array / element-collection column. */
    private static final String ARRAY_SUFFIX = "[]";

    /** SQL type rendered for unknown {@code java.*} reference types. */
    private static final String FALLBACK = VARCHAR;

    /**
     * The SQL type for a time span.
     *
     * <p>
     * Qualified rather than a bare {@code interval}: the SQL standard requires
     * the qualifier, and a parser that enforces it — jOOQ's H2-backed DDL
     * simulator, used to derive its code-generation schema — rejects the
     * unqualified form outright. PostgreSQL accepts both.
     * </p>
     */
    private static final String INTERVAL = "interval day to second";

    /**
     * Fixed mapping from a fully-qualified Java type name to a
     * portable SQL type. Primitive and boxed forms share the same
     * target. Iteration order is irrelevant — lookups are by key.
     */
    private static final Map<String,
        String> BY_FQN = Map.ofEntries(Map.entry("java.lang.String", VARCHAR), Map.entry("java.util.UUID", "uuid"),
            Map.entry("java.lang.Boolean", BOOLEAN), Map.entry(BOOLEAN, BOOLEAN), Map.entry("java.lang.Byte", SMALLINT),
            Map.entry("byte", SMALLINT), Map.entry("java.lang.Short", SMALLINT), Map.entry("short", SMALLINT),
            Map.entry("java.lang.Integer", INTEGER), Map.entry("int", INTEGER), Map.entry("java.lang.Long", BIGINT),
            Map.entry("long", BIGINT), Map.entry("java.lang.Float", REAL), Map.entry("float", REAL),
            Map.entry("java.lang.Double", DOUBLE), Map.entry("double", DOUBLE), Map.entry("java.lang.Character", CHAR),
            Map.entry(CHAR, CHAR), Map.entry("java.math.BigDecimal", NUMERIC),
            Map.entry("java.math.BigInteger", NUMERIC), Map.entry("java.time.LocalDate", "date"),
            Map.entry("java.time.LocalTime", "time"), Map.entry("java.time.OffsetTime", "timetz"),
            Map.entry("java.time.LocalDateTime", TIMESTAMP), Map.entry("java.time.Instant", TIMESTAMPTZ),
            Map.entry("java.time.OffsetDateTime", TIMESTAMPTZ), Map.entry("java.time.ZonedDateTime", TIMESTAMPTZ),
            Map.entry("java.util.Date", TIMESTAMP), Map.entry("java.sql.Timestamp", TIMESTAMP),
            Map.entry("java.time.Duration", INTERVAL), Map.entry("java.net.URI", VARCHAR));

    private SqlTypeMapper() {

        // Not instantiable
    }

    /**
     * Resolves a portable SQL type name for the given JavaPoet type.
     *
     * <p>
     * Parameterized collection types (e.g. {@code List<String>},
     * {@code Set<Tag>}) render as {@code <element-type>[]} to convey
     * the element-collection shape. Byte arrays render as
     * {@code blob}. Enums and unknown reference types fall back to
     * their lower-cased simple name.
     * </p>
     *
     * {@snippet :
     *
     * String sql = SqlTypeMapper.toSqlType(TypeName.get(long.class)); // "bigint"
     * }
     *
     * @param  type the field type
     * @return      the portable SQL type name
     */
    public static String toSqlType(final TypeName type) {

        if (type instanceof final ArrayTypeName arrayType) {

            return arrayElementSql(arrayType);
        }

        if (type instanceof final ParameterizedTypeName parameterized) {

            return parameterizedSql(parameterized);
        }
        return scalarSql(type);
    }

    private static String scalarSql(final TypeName type) {

        if (type instanceof final ClassName className) {

            return mappedOr(className.canonicalName(), className.simpleName());
        }
        return mappedOr(type.toString(), type.toString());
    }

    private static String arrayElementSql(final ArrayTypeName arrayType) {

        if (TypeName.BYTE.equals(arrayType.componentType)) {

            return "bytea";
        }
        return toSqlType(arrayType.componentType) + ARRAY_SUFFIX;
    }

    private static String parameterizedSql(final ParameterizedTypeName parameterized) {

        if (parameterized.typeArguments.isEmpty()) {

            return mappedOr(parameterized.rawType.canonicalName(), parameterized.rawType.simpleName());
        }
        return toSqlType(parameterized.typeArguments.get(parameterized.typeArguments.size() - 1)) + ARRAY_SUFFIX;
    }

    private static String mappedOr(final String fqn, final String simpleName) {

        final String mapped = BY_FQN.get(fqn);

        if (mapped != null) {

            return mapped;
        }

        if (fqn.startsWith("java.")) {

            return FALLBACK;
        }
        return simpleName.toLowerCase(Locale.ROOT);
    }
}

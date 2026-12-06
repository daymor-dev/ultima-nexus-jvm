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
import java.util.Map;

/**
 * The family a column type belongs to when a persistence provider checks a
 * mapped column against the database.
 *
 * <p>
 * Schema validation does not compare type spellings: {@code bigint} and
 * {@code int8}, {@code varchar(80)} and {@code text},
 * {@code timestamp(6) with time zone} and {@code timestamptz} are the same
 * column to the provider, because it compares the JDBC type each side
 * resolves to. Two types match when they share a family, when both are
 * exact decimals, or when both are floating-point numbers. A type with no
 * family of its own ({@link #OTHER} — {@code tsvector}, an array, a vendor
 * type) only matches by name, and the provider cuts a declared type at its
 * first {@code (} before comparing the name, so a declaration carrying a
 * whole column definition never matches.
 * </p>
 *
 * {@snippet :
 *
 * SqlTypeFamily family = SqlTypeFamily.ofDeclared("timestamp(6) with time zone");
 *
 * assert family == SqlTypeFamily.TIMESTAMP_WITH_ZONE;
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum SqlTypeFamily {

    /** Variable-length text: {@code varchar}, {@code text}. */
    TEXT,

    /** Fixed-length characters: {@code char}, {@code bpchar}. */
    CHARACTER,

    /** {@code boolean}. */
    BOOLEAN,

    /** 16-bit integers, the column a byte or a short is stored in. */
    SMALLINT,

    /** 32-bit integers. */
    INTEGER,

    /** 64-bit integers. */
    BIGINT,

    /** Exact decimals: {@code numeric}, {@code decimal}. */
    DECIMAL,

    /** Floating-point numbers of any precision. */
    FLOATING,

    /** A calendar date. */
    DATE,

    /** A local time of day. */
    TIME,

    /** A time of day with its offset. */
    TIME_WITH_ZONE,

    /** A local timestamp. */
    TIMESTAMP,

    /** An instant: a timestamp stored with its zone. */
    TIMESTAMP_WITH_ZONE,

    /** {@code uuid}. */
    UUID,

    /** Binary data: {@code bytea}. */
    BINARY,

    /** A JSON document: {@code json}, {@code jsonb}. */
    JSON,

    /** A duration stored as an interval. */
    INTERVAL,

    /** A type with no family of its own, which only matches by name. */
    OTHER;

    /** The suffix of an array type. */
    private static final String ARRAY_SUFFIX = "[]";

    /** The character opening a type's arguments. */
    private static final char OPEN_PARENTHESIS = '(';

    /** The character closing a type's arguments. */
    private static final char CLOSE_PARENTHESIS = ')';

    /** The prefix every interval type starts with. */
    private static final String INTERVAL_PREFIX = "interval";

    /** PostgreSQL's name for variable-length text. */
    private static final String VARCHAR_NAME = "varchar";

    /** PostgreSQL's name for fixed-length characters. */
    private static final String BPCHAR_NAME = "bpchar";

    /** PostgreSQL's name for a boolean. */
    private static final String BOOL_NAME = "bool";

    /** PostgreSQL's name for a 16-bit integer. */
    private static final String INT2_NAME = "int2";

    /** PostgreSQL's name for a 32-bit integer. */
    private static final String INT4_NAME = "int4";

    /** PostgreSQL's name for a 64-bit integer. */
    private static final String INT8_NAME = "int8";

    /** PostgreSQL's name for an exact decimal. */
    private static final String NUMERIC_NAME = "numeric";

    /** PostgreSQL's name for a single-precision number. */
    private static final String FLOAT4_NAME = "float4";

    /** PostgreSQL's name for a double-precision number. */
    private static final String FLOAT8_NAME = "float8";

    /** PostgreSQL's name for a local time. */
    private static final String TIME_NAME = "time";

    /** PostgreSQL's name for a time with its offset. */
    private static final String TIMETZ_NAME = "timetz";

    /** PostgreSQL's name for a local timestamp. */
    private static final String TIMESTAMP_NAME = "timestamp";

    /** PostgreSQL's name for a timestamp with its zone. */
    private static final String TIMESTAMPTZ_NAME = "timestamptz";

    /**
     * The name PostgreSQL reports for a type spelled another way, which is
     * the name a type without a family is compared by.
     */
    private static final Map<String,
        String> REPORTED_NAMES = Map.ofEntries(Map.entry("character varying", VARCHAR_NAME),
            Map.entry("character", BPCHAR_NAME), Map.entry("char", BPCHAR_NAME), Map.entry("boolean", BOOL_NAME),
            Map.entry("tinyint", INT2_NAME), Map.entry("smallint", INT2_NAME), Map.entry("integer", INT4_NAME),
            Map.entry("int", INT4_NAME), Map.entry("bigint", INT8_NAME), Map.entry("decimal", NUMERIC_NAME),
            Map.entry("real", FLOAT4_NAME), Map.entry("float", FLOAT8_NAME), Map.entry("double precision", FLOAT8_NAME),
            Map.entry("time without time zone", TIME_NAME), Map.entry("time with time zone", TIMETZ_NAME),
            Map.entry("timestamp without time zone", TIMESTAMP_NAME),
            Map.entry("timestamp with time zone", TIMESTAMPTZ_NAME));

    /** The family of each type, by the name PostgreSQL reports for it. */
    private static final Map<String,
        SqlTypeFamily> BY_REPORTED_NAME = Map.ofEntries(Map.entry(VARCHAR_NAME, TEXT), Map.entry("text", TEXT),
            Map.entry(BPCHAR_NAME, CHARACTER), Map.entry(BOOL_NAME, BOOLEAN), Map.entry(INT2_NAME, SMALLINT),
            Map.entry("smallserial", SMALLINT), Map.entry(INT4_NAME, INTEGER), Map.entry("serial", INTEGER),
            Map.entry(INT8_NAME, BIGINT), Map.entry("bigserial", BIGINT), Map.entry(NUMERIC_NAME, DECIMAL),
            Map.entry(FLOAT4_NAME, FLOATING), Map.entry(FLOAT8_NAME, FLOATING), Map.entry("date", DATE),
            Map.entry(TIME_NAME, TIME), Map.entry(TIMETZ_NAME, TIME_WITH_ZONE), Map.entry(TIMESTAMP_NAME, TIMESTAMP),
            Map.entry(TIMESTAMPTZ_NAME, TIMESTAMP_WITH_ZONE), Map.entry("uuid", UUID), Map.entry("bytea", BINARY),
            Map.entry("json", JSON), Map.entry("jsonb", JSON));

    /**
     * Returns the family of a declared column type.
     *
     * {@snippet :
     *
     * SqlTypeFamily family = SqlTypeFamily.ofDeclared("varchar(80)");
     * }
     *
     * @param  declaredType the type as a script or a mapping declares it,
     *                      arguments included.
     * @return              its family, {@link #OTHER} when it has none.
     */
    public static SqlTypeFamily ofDeclared(final String declaredType) {

        final String baseName = baseName(declaredType);

        if (baseName.endsWith(ARRAY_SUFFIX)) {

            return OTHER;
        }

        if (baseName.startsWith(INTERVAL_PREFIX)) {

            return INTERVAL;
        }
        return BY_REPORTED_NAME.getOrDefault(REPORTED_NAMES.getOrDefault(baseName, baseName), OTHER);
    }

    /**
     * Returns the name a mapped type is compared by when its family does not
     * decide the match: the declaration cut at its first {@code (}, as the
     * provider cuts it, in the spelling the database reports.
     *
     * {@snippet :
     *
     * String name = SqlTypeFamily.comparedName("tsvector");
     * }
     *
     * @param  declaredType the type as the mapping declares it.
     * @return              the compared name.
     */
    public static String comparedName(final String declaredType) {

        final int open = declaredType.indexOf(OPEN_PARENTHESIS);
        final String cut;

        if (open < 0) {

            cut = declaredType;
        } else {

            cut = declaredType.substring(0, open);
        }
        return reportedName(normalized(cut));
    }

    /**
     * Returns the name the database reports for a created column type: the
     * declaration without its arguments, in the database's own spelling.
     *
     * {@snippet :
     *
     * String name = SqlTypeFamily.reportedName("timestamp(6) with time zone");
     * }
     *
     * @param  declaredType the type as the script creates it.
     * @return              the reported name.
     */
    public static String reportedName(final String declaredType) {

        final String baseName = baseName(declaredType);
        return REPORTED_NAMES.getOrDefault(baseName, baseName);
    }

    /**
     * Returns whether a column the mapping declares is the column the database
     * holds, by family first and by name for a type without a family.
     *
     * {@snippet :
     *
     * boolean same = SqlTypeFamily.BIGINT.matches("bigint", SqlTypeFamily.BIGINT, "int8");
     * }
     *
     * @param  mappedType     the type the mapping declares.
     * @param  databaseFamily the family of the created column.
     * @param  databaseType   the type the script creates.
     * @return                whether the provider accepts the column.
     */
    public boolean matches(final String mappedType, final SqlTypeFamily databaseFamily, final String databaseType) {

        final boolean sameFamily = this != OTHER && this == databaseFamily;
        return sameFamily || comparedName(mappedType).equals(reportedName(databaseType));
    }

    private static String baseName(final String declaredType) {

        final StringBuilder base = new StringBuilder(declaredType.length());
        int depth = 0;

        for (int i = 0; i < declaredType.length(); i++) {

            final char ch = declaredType.charAt(i);

            if (ch == OPEN_PARENTHESIS) {

                depth++;
            } else if (ch == CLOSE_PARENTHESIS) {

                depth = Math.max(0, depth - 1);
            } else if (depth == 0) {

                base.append(ch);
            }
        }
        return normalized(base.toString());
    }

    private static String normalized(final String type) {

        return type.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}

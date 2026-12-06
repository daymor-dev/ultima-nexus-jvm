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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;

/**
 * How one unique field takes a distinct value on every seeded row.
 *
 * <p>
 * Row {@code n} of a seed carries the value derived from {@code n}, so two rows
 * of one seed never repeat it, and the same row index always yields the same
 * value: a failing suite reads the same data on every run. The value is
 * written three ways that agree by construction: as the Java expression the
 * test-data builder assigns, as the JSON literal a request body carries for a
 * row index known when the suite is generated, and as the Java expression that
 * renders that literal for a row index known only at run time.
 * </p>
 *
 * {@snippet :
 *
 * for (SeedVariation variation: UniqueSeedFields.of(metadata)) {
 *
 *     factory.add(".$N($L)", variation.fieldName(), variation.value(CodeBlock.of("index")));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    UniqueSeedFields
 * @since  0.9.0
 */
public sealed interface SeedVariation {

    /**
     * The field the variation assigns.
     *
     * @return the field name.
     */
    String fieldName();

    /**
     * The Java expression of the field's value on the row the index names.
     *
     * @param  index an {@code int} expression naming the row.
     * @return       the value expression, of the field's own type.
     */
    CodeBlock value(CodeBlock index);

    /**
     * The JSON literal of the field's value on a row known when the suite is
     * generated.
     *
     * @param  row the row index.
     * @return     the JSON value literal.
     */
    String json(int row);

    /**
     * The Java {@code String} expression rendering the field's JSON literal on
     * the row an {@code int} variable names at run time.
     *
     * @param  indexVariable the row variable in scope.
     * @return               the expression; safe to concatenate to a
     *                       {@code String} on either side.
     */
    CodeBlock json(String indexVariable);

    /**
     * A text value: a fixed prefix followed by the row index.
     *
     * @param fieldName the field name.
     * @param prefix    the text preceding the row index.
     */
    record Text(String fieldName, String prefix) implements SeedVariation {

        @Override
        public CodeBlock value(final CodeBlock index) {

            return CodeBlock.of("$S + $L", prefix, index);
        }

        @Override
        public String json(final int row) {

            return '"' + prefix + row + '"';
        }

        @Override
        public CodeBlock json(final String indexVariable) {

            return CodeBlock.of("$S + $N + $S", "\"" + prefix, indexVariable, "\"");
        }
    }

    /**
     * A numeric value counting up from a base.
     *
     * @param fieldName the field name.
     * @param type      the declared field type, primitive or boxed.
     * @param base      the value of row zero.
     */
    record Number(String fieldName, TypeName type, long base) implements SeedVariation {

        /** {@code java.math.BigDecimal}. */
        private static final ClassName BIG_DECIMAL = ClassName.get(BigDecimal.class);

        /** {@code java.math.BigInteger}. */
        private static final ClassName BIG_INTEGER = ClassName.get(BigInteger.class);

        @Override
        public CodeBlock value(final CodeBlock index) {

            final TypeName unboxed = unboxed();
            final CodeBlock value;

            if (TypeName.INT.equals(unboxed)) {

                value = CodeBlock.of("$L + $L", base, index);
            } else if (TypeName.SHORT.equals(unboxed)) {

                value = CodeBlock.of("(short) ($L + $L)", base, index);
            } else if (TypeName.DOUBLE.equals(unboxed)) {

                value = CodeBlock.of("$L.0 + $L", base, index);
            } else if (TypeName.FLOAT.equals(unboxed)) {

                value = CodeBlock.of("$L.0f + $L", base, index);
            } else if (BIG_DECIMAL.equals(type) || BIG_INTEGER.equals(type)) {

                value = CodeBlock.of("$T.valueOf($LL + $L)", type, base, index);
            } else {

                value = CodeBlock.of("$LL + $L", base, index);
            }
            return value;
        }

        @Override
        public String json(final int row) {

            return String.valueOf(base + row);
        }

        @Override
        public CodeBlock json(final String indexVariable) {

            return CodeBlock.of("($LL + $N)", base, indexVariable);
        }

        private TypeName unboxed() {

            if (type.isBoxedPrimitive()) {

                return type.unbox();
            }
            return type;
        }
    }

    /**
     * A {@code java.time} value moving forward from the shared sample by one
     * unit per row: a day for a date, a second for everything else.
     *
     * @param fieldName the field name.
     * @param type      the {@code java.time} type.
     * @param sample    the ISO-8601 text of row zero.
     */
    record Temporal(String fieldName, ClassName type, String sample) implements SeedVariation {

        /** The type stepped by days rather than seconds: it has no time of day. */
        private static final String DATE = "LocalDate";

        /** How each type moves a sample forward by a number of rows, keyed by its simple name. */
        private static final Map<String, BiFunction<String, Integer, Object>> STEPS
            = Map.of(DATE, (text, rows) -> LocalDate.parse(text).plusDays(rows), "LocalTime",
                (text, rows) -> LocalTime.parse(text).plusSeconds(rows), "LocalDateTime",
                (text, rows) -> LocalDateTime.parse(text).plusSeconds(rows), "OffsetDateTime",
                (text, rows) -> OffsetDateTime.parse(text).plusSeconds(rows), "OffsetTime",
                (text, rows) -> OffsetTime.parse(text).plusSeconds(rows), "ZonedDateTime",
                (text, rows) -> ZonedDateTime.parse(text).plusSeconds(rows), "Instant",
                (text, rows) -> Instant.parse(text).plusSeconds(rows), "Duration",
                (text, rows) -> Duration.parse(text).plusSeconds(rows));

        @Override
        public CodeBlock value(final CodeBlock index) {

            return CodeBlock.of("$T.parse($S).$N($L)", type, sample, step(), index);
        }

        @Override
        public String json(final int row) {

            return '"' + shifted(row) + '"';
        }

        @Override
        public CodeBlock json(final String indexVariable) {

            return CodeBlock.of("$S + $T.parse($S).$N($N) + $S", "\"", type, sample, step(), indexVariable, "\"");
        }

        private String step() {

            if (DATE.equals(type.simpleName())) {

                return "plusDays";
            }
            return "plusSeconds";
        }

        // The literal of a row known now is the very text the run-time expression prints for it: both go through the
        // type's own parse and toString.
        private String shifted(final int row) {

            final BiFunction<String, Integer, Object> step = STEPS.get(type.simpleName());

            if (step == null) {

                throw new IllegalStateException("no row step for " + type);
            }
            return step.apply(sample, row).toString();
        }
    }

    /**
     * A {@code UUID} whose low half counts up from a base.
     *
     * @param fieldName the field name.
     * @param base      the low half of row zero.
     */
    record Identifier(String fieldName, long base) implements SeedVariation {

        /** {@code java.util.UUID}. */
        private static final ClassName UUID_TYPE = ClassName.get(UUID.class);

        @Override
        public CodeBlock value(final CodeBlock index) {

            return CodeBlock.of("new $T(0L, $LL + $L)", UUID_TYPE, base, index);
        }

        @Override
        public String json(final int row) {

            return '"' + new UUID(0L, base + row).toString() + '"';
        }

        @Override
        public CodeBlock json(final String indexVariable) {

            return CodeBlock.of("$S + new $T(0L, $LL + $N) + $S", "\"", UUID_TYPE, base, indexVariable, "\"");
        }
    }
}

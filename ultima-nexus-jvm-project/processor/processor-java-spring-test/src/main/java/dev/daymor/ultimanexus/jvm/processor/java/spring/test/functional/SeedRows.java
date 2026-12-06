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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SeedVariation;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.UniqueSeedFields;

/**
 * The rows a suite seeds several of, each one distinct on every unique field.
 *
 * <p>
 * Every suite part that stores more than one row of an entity names each row by
 * its index in the seed, whether the row is built by the test-data builder and
 * stored directly or posted to the application as a JSON body. Row {@code n} is
 * the builder's {@code a<Entity>(n)} on the one path and the create body with
 * the same values on the other, so the two paths seed the same data and no two
 * rows of one seed break a unique constraint.
 * </p>
 *
 * {@snippet :
 *
 * method.addStatement("$N.save($L)", repository, SeedRows.entity(builderType, "Branch", CodeBlock.of("index")));
 * method.addStatement(POST_ROW, MEDIA_TYPE, SeedRows.body(metadata, 2, Map.of("label", "\"Other\"")));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SeedRows {

    /** Marks where a varied value goes in a body rendered before its row is known. */
    private static final char PLACEHOLDER_BOUND = '\u0001';

    private SeedRows() {

        // Not instantiable
    }

    /**
     * The builder expression of one seeded row.
     *
     * @param  builderType the entity's test-data builder.
     * @param  simpleName  the entity's simple name.
     * @param  index       an {@code int} expression naming the row.
     * @return             the {@code a<Entity>(index)} expression.
     */
    static CodeBlock entity(final ClassName builderType, final String simpleName, final CodeBlock index) {

        return CodeBlock.of("$T.a$L($L)", builderType, simpleName, index);
    }

    /**
     * The builder expression of one seeded row known when the suite is
     * generated.
     *
     * @param  builderType the entity's test-data builder.
     * @param  simpleName  the entity's simple name.
     * @param  row         the row index.
     * @return             the {@code a<Entity>(row)} expression.
     */
    static CodeBlock entity(final ClassName builderType, final String simpleName, final int row) {

        return entity(builderType, simpleName, CodeBlock.of("$L", row));
    }

    /**
     * The text a write puts in one field of one row, distinct per row when the
     * field is varied for a unique rule.
     *
     * <p>
     * A write that sets the same text on several rows breaks a unique rule on
     * that field, so each row of such a write takes the varied value of its own
     * row index instead; a field no rule constrains keeps the shared value.
     * </p>
     *
     * @param  metadata the entity metadata.
     * @param  field    a text field.
     * @param  row      the row index; seeds use the first rows, so a write
     *                  that must differ from every seeded row passes an index
     *                  past them.
     * @param  shared   the value every row takes when the field is not varied.
     * @return          the raw text, without JSON quotes.
     */
    static String text(final EntityMetadata metadata, final String field, final int row, final String shared) {

        for (final SeedVariation variation: UniqueSeedFields.of(metadata)) {

            if (variation instanceof final SeedVariation.Text text && text.fieldName().equals(field)) {

                return text.prefix() + row;
            }
        }
        return shared;
    }

    /**
     * The create body of one seeded row known when the suite is generated.
     *
     * @param  metadata  the entity metadata.
     * @param  row       the row index.
     * @param  overrides the JSON value literal per field the scenario fixes;
     *                   a fixed field keeps the scenario's value.
     * @return           the JSON object literal.
     */
    static String body(final EntityMetadata metadata, final int row, final Map<String, String> overrides) {

        return FtRequestBodyEmitter.bodyObjectWith(metadata, values(metadata, row, overrides));
    }

    /**
     * The create body of the seeded row an {@code int} variable names at run
     * time.
     *
     * @param  metadata      the entity metadata.
     * @param  indexVariable the row variable in scope.
     * @return               the {@code String} expression of the JSON object.
     */
    static CodeBlock body(final EntityMetadata metadata, final String indexVariable) {

        return body(metadata, indexVariable, Map.of());
    }

    /**
     * The create body of the seeded row an {@code int} variable names at run
     * time, with some fields carrying values computed at run time as well.
     *
     * @param  metadata      the entity metadata.
     * @param  indexVariable the row variable in scope.
     * @param  computed      the {@code String} expression of the JSON value
     *                       literal per field the caller computes; a computed
     *                       field keeps the caller's value.
     * @return               the {@code String} expression of the JSON object.
     */
    static CodeBlock body(
        final EntityMetadata metadata, final String indexVariable, final Map<String, CodeBlock> computed) {

        final Map<String, CodeBlock> values = new LinkedHashMap<>();

        for (final SeedVariation variation: UniqueSeedFields.of(metadata)) {

            values.put(variation.fieldName(), variation.json(indexVariable));
        }
        values.putAll(computed);

        if (values.isEmpty()) {

            return CodeBlock.of("$S", FtRequestBodyEmitter.bodyObject(metadata, false));
        }
        final List<CodeBlock> expressions = new ArrayList<>(values.values());
        final Map<String, String> markers = new LinkedHashMap<>();

        for (final String field: values.keySet()) {

            markers.put(field, marker(markers.size()));
        }
        return joined(FtRequestBodyEmitter.bodyObjectWith(metadata, Collections.unmodifiableMap(markers)), expressions);
    }

    /**
     * The JSON value literal of every varied field on one row known when the
     * suite is generated, with the fields a scenario fixes keeping its values.
     *
     * @param  metadata  the entity metadata.
     * @param  row       the row index.
     * @param  overrides the JSON value literal per field the scenario fixes.
     * @return           the JSON value literal per field, in declaration order.
     */
    static
        Map<String, String> values(final EntityMetadata metadata, final int row, final Map<String, String> overrides) {

        final Map<String, String> values = new LinkedHashMap<>();

        for (final SeedVariation variation: UniqueSeedFields.of(metadata)) {

            values.put(variation.fieldName(), variation.json(row));
        }
        values.putAll(overrides);
        return Collections.unmodifiableMap(values);
    }

    /**
     * The placeholder standing for a run-time value in a literal rendered
     * before the value is known; {@link #joined(String, List)} replaces it.
     *
     * @param  index the index of the value's expression.
     * @return       the placeholder.
     */
    static String marker(final int index) {

        return String.valueOf(PLACEHOLDER_BOUND) + index + PLACEHOLDER_BOUND;
    }

    /**
     * The {@code String} expression of a literal whose placeholders are
     * replaced by run-time values.
     *
     * @param  rendered    the literal, carrying {@link #marker(int)}
     *                     placeholders.
     * @param  expressions the {@code String} expression of each placeholder's
     *                     value, by placeholder index.
     * @return             the concatenation expression.
     */
    static CodeBlock joined(final String rendered, final List<CodeBlock> expressions) {

        final List<CodeBlock> parts = new ArrayList<>();
        int from = 0;
        int open = rendered.indexOf(PLACEHOLDER_BOUND);

        while (open >= 0) {

            final int close = rendered.indexOf(PLACEHOLDER_BOUND, open + 1);

            if (open > from) {

                parts.add(CodeBlock.of("$S", rendered.substring(from, open)));
            }
            parts.add(expressions.get(Integer.parseInt(rendered.substring(open + 1, close))));
            from = close + 1;
            open = rendered.indexOf(PLACEHOLDER_BOUND, from);
        }

        if (from < rendered.length()) {

            parts.add(CodeBlock.of("$S", rendered.substring(from)));
        }
        return CodeBlock.join(parts, " + ");
    }
}

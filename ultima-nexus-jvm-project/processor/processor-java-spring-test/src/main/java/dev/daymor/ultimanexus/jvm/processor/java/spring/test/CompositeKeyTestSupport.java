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

import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.java.spring.test.CompositeKeyTestInfo.Component;

/**
 * Renders the deterministic identifier values a generated test needs for
 * a composite-key ({@code @EmbeddedId}) entity.
 *
 * <p>
 * Three artefacts must agree on the same canonical value for each
 * composite-key component: the test-data builder (which sets the embedded
 * id on the persisted entity), the functional test's path segment (which
 * the generated {@code Converter<String, {Entity}Id>} parses back), and
 * the functional test's POST body (which carries the id under the
 * {@code Identifiable} {@code id} JSON key). This helper owns that
 * canonical value per component type so the three stay consistent: a
 * {@code String} component yields {@code "SampleKey"}, a numeric component
 * a small positive sentinel, and a {@code UUID} a fixed seeded value. The
 * functional-test path is rendered as {@code SampleKey:SampleKey},
 * matching {@link dev.daymor.ultimanexus.jvm.processor.java.spring.CompositeIdConverterGenerator}'s delimiter.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
public final class CompositeKeyTestSupport {

    /** The delimiter joining composite-key components in a single path segment. */
    public static final String PATH_DELIMITER = ":";

    /** JavaPoet template constructing the composite-key instance. */
    private static final String NEW_ID = "new $T($L)";

    /** JavaPoet template coercing a string literal to a {@code UUID}. */
    private static final String UUID_FROM_STRING = "$T.fromString($S)";

    /** The opening of the nested {@code "id":{...}} JSON fragment. */
    private static final String NESTED_ID_OPEN = "\"id\":{";

    /** Deterministic numeric sentinel for a present numeric component. */
    private static final int SAMPLE_NUMBER = 100;

    /** Numeric value guaranteed absent from the seeded rows. */
    private static final int ABSENT_NUMBER = -1;

    /** Deterministic, path-safe {@code String} component sample (no delimiter character). */
    private static final String SAMPLE_STRING = "SampleKey";

    /** {@code String} value guaranteed absent from the seeded rows. */
    private static final String ABSENT_STRING = "absent";

    /** Fixed seed {@code UUID} for a present component. */
    private static final String SAMPLE_UUID = "11111111-1111-1111-1111-111111111111";

    /** {@code UUID} value guaranteed absent from the seeded rows. */
    private static final String ABSENT_UUID = "00000000-0000-0000-0000-000000000000";

    private CompositeKeyTestSupport() {

        // Not instantiable
    }

    /**
     * Renders {@code new {Entity}Id(arg1, arg2, ...)} with the canonical
     * sample value for each component.
     *
     * @param  info the composite-key shape.
     * @return      a {@code new {Entity}Id(...)} expression.
     */
    public static CodeBlock newIdExpression(final CompositeKeyTestInfo info) {

        return CodeBlock.of(NEW_ID, info.idType(), idArguments(info, false));
    }

    /**
     * Renders {@code new {Entity}Id(arg1, arg2, ...)} with values
     * guaranteed not to match any seeded row, for the not-found path.
     *
     * @param  info the composite-key shape.
     * @return      a {@code new {Entity}Id(...)} expression of an absent
     *              identity.
     */
    public static CodeBlock absentIdExpression(final CompositeKeyTestInfo info) {

        return CodeBlock.of(NEW_ID, info.idType(), idArguments(info, true));
    }

    /**
     * Renders {@code new {Entity}Id(arg1, arg2, ...)} whose components
     * are derived from a loop-index variable so each seeded row gets a
     * distinct client-supplied identity (a fixed id would collide on the
     * primary key across a multi-row seed).
     *
     * @param  info     the composite-key shape.
     * @param  indexVar the in-scope {@code int} loop-index variable name.
     * @return          a {@code new {Entity}Id(...)} expression unique per
     *                  index.
     */
    public static CodeBlock indexedIdExpression(final CompositeKeyTestInfo info, final String indexVar) {

        final CodeBlock.Builder args = CodeBlock.builder();
        boolean first = true;

        for (final Component component: info.components()) {

            if (!first) {

                args.add(", ");
            }
            args.add(indexedValueExpression(component.type(), indexVar));
            first = false;
        }
        return CodeBlock.of(NEW_ID, info.idType(), args.build());
    }

    private static CodeBlock indexedValueExpression(final TypeName type, final String indexVar) {

        final TypeName boxed = boxed(type);
        final CodeBlock value;

        if (boxed.equals(ClassName.get(String.class))) {

            value = CodeBlock.of("$S + $L", "seed-", indexVar);
        } else if (boxed.equals(ClassName.get(UUID.class))) {

            value = CodeBlock.of("new $T(0L, $L + 1L)", UUID.class, indexVar);
        } else if (boxed.equals(ClassName.get(Long.class))) {

            value = CodeBlock.of("(long) ($L + 1)", indexVar);
        } else if (boxed.equals(ClassName.get(Short.class))) {

            value = CodeBlock.of("(short) ($L + 1)", indexVar);
        } else {

            value = CodeBlock.of("$L + 1", indexVar);
        }
        return value;
    }

    private static CodeBlock idArguments(final CompositeKeyTestInfo info, final boolean absent) {

        final CodeBlock.Builder args = CodeBlock.builder();
        boolean first = true;

        for (final Component component: info.components()) {

            if (!first) {

                args.add(", ");
            }
            args.add(valueExpression(component.type(), absent));
            first = false;
        }
        return args.build();
    }

    private static CodeBlock valueExpression(final TypeName type, final boolean absent) {

        final TypeName boxed = boxed(type);

        if (boxed.equals(ClassName.get(String.class))) {

            return CodeBlock.of("$S", stringValue(absent));
        }

        if (boxed.equals(ClassName.get(UUID.class))) {

            return CodeBlock.of(UUID_FROM_STRING, UUID.class, uuidValue(absent));
        }
        return numericLiteral(boxed, numericValue(absent));
    }

    private static CodeBlock numericLiteral(final TypeName boxed, final int value) {

        if (boxed.equals(ClassName.get(Long.class))) {

            return CodeBlock.of("$LL", value);
        }

        if (boxed.equals(ClassName.get(Short.class))) {

            return CodeBlock.of("(short) $L", value);
        }
        return CodeBlock.of("$L", value);
    }

    /**
     * Renders the canonical id as the {@code component1:component2} path
     * segment the generated converter parses back, matching the values
     * {@link #newIdExpression(CompositeKeyTestInfo)} sets on the persisted
     * entity.
     *
     * @param  info the composite-key shape.
     * @return      the canonical path segment.
     */
    public static String canonicalPathSegment(final CompositeKeyTestInfo info) {

        return pathSegment(info, false);
    }

    /**
     * Renders an absent identity as a well-formed path segment that
     * matches no seeded row, for the not-found assertion.
     *
     * @param  info the composite-key shape.
     * @return      the absent path segment.
     */
    public static String absentPathSegment(final CompositeKeyTestInfo info) {

        return pathSegment(info, true);
    }

    private static String pathSegment(final CompositeKeyTestInfo info, final boolean absent) {

        final StringBuilder segment = new StringBuilder();
        boolean first = true;

        for (final Component component: info.components()) {

            if (!first) {

                segment.append(PATH_DELIMITER);
            }
            segment.append(plainValue(component.type(), absent));
            first = false;
        }
        return segment.toString();
    }

    /**
     * Renders the flat {@code "id":<value>} JSON fragment a strongly-typed
     * save body carries under a SPLIT / SINGLE topology, where the wire id
     * is the single inner value rather than the nested embeddable object.
     *
     * @param  info the single-component strongly-typed shape.
     * @return      the flat id JSON fragment (no leading or trailing comma).
     */
    public static String flatIdJsonFragment(final CompositeKeyTestInfo info) {

        return "\"id\":" + jsonValue(info.components().get(0).type());
    }

    /**
     * Renders the nested {@code "id":{"c1":v1,"c2":v2}} JSON fragment a
     * composite-key save body carries under the {@code Identifiable}
     * {@code id} key, with the canonical sample value per component.
     *
     * @param  info the composite-key shape.
     * @return      the nested id JSON fragment (no leading or trailing
     *              comma).
     */

    public static String nestedIdJsonFragment(final CompositeKeyTestInfo info) {

        final StringBuilder json = new StringBuilder(NESTED_ID_OPEN);
        boolean first = true;

        for (final Component component: info.components()) {

            if (!first) {

                json.append(',');
            }
            json.append('"').append(component.fieldName()).append("\":").append(jsonValue(component.type()));
            first = false;
        }
        return json.append('}').toString();
    }

    /**
     * Builds a {@code CodeBlock} that, at runtime, renders the nested
     * {@code "id":{...}} JSON fragment from a {@code String[]} of the id
     * path's split components — so the body id always matches the path id,
     * including the deliberately-absent not-found path. A {@code String}
     * component is quoted around the array element; a numeric component is
     * emitted bare.
     *
     * @param  info     the composite-key shape.
     * @param  partsVar the in-scope {@code String[]} variable name holding
     *                  the split id components.
     * @return          a string-concatenation expression producing the
     *                  nested id JSON fragment.
     */
    public static CodeBlock nestedIdJsonFromParts(final CompositeKeyTestInfo info, final String partsVar) {

        final CodeBlock.Builder expression = CodeBlock.builder().add("$S", NESTED_ID_OPEN);

        for (int index = 0; index < info.components().size(); index++) {

            final Component component = info.components().get(index);
            String separator = ",";

            if (index == 0) {

                separator = "";
            }
            expression.add(" + $S + $L + $S", separator + '"' + component.fieldName() + "\":" + openQuote(component),
                partsVar + '[' + index + ']', closeQuote(component));
        }
        return expression.add(" + $S", "}").build();
    }

    private static String openQuote(final Component component) {

        final TypeName boxed = boxed(component.type());

        if (boxed.equals(ClassName.get(String.class)) || boxed.equals(ClassName.get(UUID.class))) {

            return "\"";
        }
        return "";
    }

    private static String closeQuote(final Component component) {

        return openQuote(component);
    }

    private static String jsonValue(final TypeName type) {

        final TypeName boxed = boxed(type);

        if (boxed.equals(ClassName.get(String.class)) || boxed.equals(ClassName.get(UUID.class))) {

            return '"' + plainValue(boxed, false) + '"';
        }
        return plainValue(boxed, false);
    }

    private static String plainValue(final TypeName type, final boolean absent) {

        final TypeName boxed = boxed(type);

        if (boxed.equals(ClassName.get(String.class))) {

            return stringValue(absent);
        }

        if (boxed.equals(ClassName.get(UUID.class))) {

            return uuidValue(absent);
        }
        return Integer.toString(numericValue(absent));
    }

    private static String stringValue(final boolean absent) {

        if (absent) {

            return ABSENT_STRING;
        }
        return SAMPLE_STRING;
    }

    private static String uuidValue(final boolean absent) {

        if (absent) {

            return ABSENT_UUID;
        }
        return SAMPLE_UUID;
    }

    private static int numericValue(final boolean absent) {

        if (absent) {

            return ABSENT_NUMBER;
        }
        return SAMPLE_NUMBER;
    }

    private static TypeName boxed(final TypeName type) {

        if (type.isPrimitive()) {

            return type.box();
        }
        return type;
    }
}

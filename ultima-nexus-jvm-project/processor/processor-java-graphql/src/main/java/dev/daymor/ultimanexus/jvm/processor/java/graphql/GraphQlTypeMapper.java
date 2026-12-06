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

package dev.daymor.ultimanexus.jvm.processor.java.graphql;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.URI;
import java.net.URL;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

/**
 * Maps a Java property type onto the GraphQL type written into the
 * schema.
 *
 * <p>
 * GraphQL's built-in scalars are only {@code Int}, {@code Float},
 * {@code String}, {@code Boolean}, and {@code ID}. Everything else — a
 * date, a UUID, a big decimal — has to be declared as a custom scalar,
 * and Spring for GraphQL ships coercings for the common ones. A type
 * this mapper does not recognise falls back to {@code String}, which is
 * always renderable and keeps an unusual property from making the whole
 * schema unloadable.
 * </p>
 *
 * {@snippet :
 *
 * String scalar = GraphQlTypeMapper.scalarOf(TypeName.get(String.class));
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlSchemaWriter
 * @since  0.9.0
 */
public final class GraphQlTypeMapper {

    /** The GraphQL scalar an unrecognised type is rendered as. */
    static final String DEFAULT_SCALAR = "String";

    /** The scalar naming an entity's identifier. */
    static final String ID_SCALAR = "ID";

    /** The GraphQL scalar of each recognised Java type, keyed by its fully-qualified name. */
    private static final Map<String, String> SCALAR_BY_TYPE = buildScalarIndex();

    private GraphQlTypeMapper() {

        // Not instantiable
    }

    /**
     * Returns the GraphQL scalar for the given property type.
     *
     * <p>
     * A collection is rendered as a list of its element's scalar, so a
     * {@code List<String>} becomes {@code [String]}.
     * </p>
     *
     * @param  type the Java type of the property.
     * @return      the GraphQL type reference, without a nullability
     *              marker.
     */
    static String scalarOf(final TypeName type) {

        if (type instanceof final ParameterizedTypeName parameterized) {

            return parameterizedScalar(parameterized);
        }

        if (type instanceof final ArrayTypeName array) {

            return "[" + scalarOf(array.componentType) + "]";
        }
        return SCALAR_BY_TYPE.getOrDefault(type.box().toString(), DEFAULT_SCALAR);
    }

    /**
     * Returns whether the given type is one the mapper recognises.
     *
     * <p>
     * An unrecognised type still renders, as {@link #DEFAULT_SCALAR},
     * but a caller may want to know it is falling back.
     * </p>
     *
     * @param  type the Java type of the property.
     * @return      {@code true} when a specific scalar is known.
     */
    static boolean isKnownScalar(final TypeName type) {

        return SCALAR_BY_TYPE.containsKey(type.box().toString());
    }

    private static String parameterizedScalar(final ParameterizedTypeName parameterized) {

        final String raw = parameterized.rawType.toString();

        if (isCollection(raw) && !parameterized.typeArguments.isEmpty()) {

            return "[" + scalarOf(parameterized.typeArguments.getFirst()) + "]";
        }
        return SCALAR_BY_TYPE.getOrDefault(raw, DEFAULT_SCALAR);
    }

    private static boolean isCollection(final String rawType) {

        return "java.util.List".equals(rawType)
            || "java.util.Set".equals(rawType)
            || "java.util.Collection".equals(rawType);
    }

    private static Map<String, String> buildScalarIndex() {

        final Map<String, String> index = new LinkedHashMap<>();
        putAll(index, "Int", Integer.class, Short.class, Byte.class);
        putAll(index, "Float", Double.class, Float.class);
        putAll(index, "Boolean", Boolean.class);
        putAll(index, DEFAULT_SCALAR, String.class, Character.class);
        // Spring for GraphQL registers these extended scalars; a long outside the Int range and a decimal both
        // lose precision if squeezed into a built-in scalar.
        putAll(index, "Long", Long.class);
        putAll(index, "BigDecimal", BigDecimal.class);
        putAll(index, "BigInteger", BigInteger.class);
        putAll(index, "Date", LocalDate.class);
        putAll(index, "LocalTime", LocalTime.class);
        putAll(index, "DateTime", OffsetDateTime.class, ZonedDateTime.class);
        putAll(index, DEFAULT_SCALAR, LocalDateTime.class, Instant.class, UUID.class, URI.class, URL.class);
        return Collections.unmodifiableMap(index);
    }

    private static void putAll(final Map<String, String> index, final String scalar, final Class<?>... types) {

        for (final Class<?> type: types) {

            index.put(ClassName.get(type).toString(), scalar);
        }
    }
}

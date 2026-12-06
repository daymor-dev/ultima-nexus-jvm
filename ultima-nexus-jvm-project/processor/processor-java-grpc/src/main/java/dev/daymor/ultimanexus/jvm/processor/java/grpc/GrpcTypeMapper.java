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

package dev.daymor.ultimanexus.jvm.processor.java.grpc;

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
 * Maps a Java property type onto the protobuf type written into the
 * generated {@code .proto}.
 *
 * <p>
 * proto3's scalar set is deliberately small and wire-oriented:
 * {@code string}, {@code bool}, the sized integers, {@code float} /
 * {@code double}, and {@code bytes}. Anything richer — a date, a UUID, a
 * big decimal — has no native representation, so it is carried as
 * {@code string} in its standard textual form. That is what keeps the
 * contract portable: a client generated in another language reads an ISO
 * date or a canonical UUID without needing a shared Java library.
 * </p>
 *
 * {@snippet :
 *
 * String protoType = GrpcTypeMapper.protoTypeOf(TypeName.get(String.class));
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcProtoRenderer
 * @since  0.9.0
 */
final class GrpcTypeMapper {

    /** The protobuf type an unrecognised or textual type is rendered as. */
    static final String DEFAULT_TYPE = "string";

    /** The protobuf label prefixing a repeated field. */
    static final String REPEATED = "repeated ";

    /** The protobuf type of each recognised Java type, keyed by its fully-qualified name. */
    private static final Map<String, String> TYPE_BY_JAVA_TYPE = buildTypeIndex();

    private GrpcTypeMapper() {

        // Not instantiable
    }

    /**
     * Returns the protobuf type for the given property type.
     *
     * <p>
     * A collection is rendered as a {@code repeated} field of its
     * element's type, so a {@code List<String>} becomes
     * {@code repeated string}.
     * </p>
     *
     * @param  type the Java type of the property.
     * @return      the protobuf type reference, including a
     *              {@code repeated} label when the type is a collection.
     */
    static String protoTypeOf(final TypeName type) {

        if (type instanceof final ParameterizedTypeName parameterized) {

            return parameterizedType(parameterized);
        }

        if (type instanceof final ArrayTypeName array) {

            return REPEATED + protoTypeOf(array.componentType);
        }
        return TYPE_BY_JAVA_TYPE.getOrDefault(type.box().toString(), DEFAULT_TYPE);
    }

    /**
     * Returns whether the given type is one the mapper recognises.
     *
     * <p>
     * An unrecognised type still renders, as {@link #DEFAULT_TYPE}, but a
     * caller may want to know it is falling back.
     * </p>
     *
     * @param  type the Java type of the property.
     * @return      {@code true} when a specific protobuf type is known.
     */
    static boolean isKnownType(final TypeName type) {

        return TYPE_BY_JAVA_TYPE.containsKey(type.box().toString());
    }

    private static String parameterizedType(final ParameterizedTypeName parameterized) {

        final String raw = parameterized.rawType.toString();

        if (isCollection(raw) && !parameterized.typeArguments.isEmpty()) {

            return REPEATED + protoTypeOf(parameterized.typeArguments.getFirst());
        }
        return TYPE_BY_JAVA_TYPE.getOrDefault(raw, DEFAULT_TYPE);
    }

    private static boolean isCollection(final String rawType) {

        return "java.util.List".equals(rawType)
            || "java.util.Set".equals(rawType)
            || "java.util.Collection".equals(rawType);
    }

    private static Map<String, String> buildTypeIndex() {

        final Map<String, String> index = new LinkedHashMap<>();
        putAll(index, "int32", Integer.class, Short.class, Byte.class);
        putAll(index, "int64", Long.class);
        putAll(index, "double", Double.class);
        putAll(index, "float", Float.class);
        putAll(index, "bool", Boolean.class);
        // A UUID, a temporal value, and an arbitrary-precision number all have no proto3 scalar. Carrying them
        // as their canonical text keeps the contract readable from any language rather than inventing a
        // framework-specific message a foreign client would have to model.
        putAll(index, DEFAULT_TYPE, String.class, Character.class, UUID.class, URI.class, URL.class, BigDecimal.class,
            BigInteger.class, LocalDate.class, LocalTime.class, LocalDateTime.class, OffsetDateTime.class,
            ZonedDateTime.class, Instant.class);
        return Collections.unmodifiableMap(index);
    }

    private static void putAll(final Map<String, String> index, final String protoType, final Class<?>... types) {

        for (final Class<?> type: types) {

            index.put(ClassName.get(type).toString(), protoType);
        }
    }
}

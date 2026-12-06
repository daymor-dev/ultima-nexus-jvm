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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;

/**
 * Emits the expression reading a text-carried value back into its Java
 * type.
 *
 * <p>
 * A UUID, a temporal value, and an arbitrary-precision number all cross
 * the wire as {@code string} because proto3 has no scalar for them. Each
 * therefore needs its own parse on the way back in, and the generator has
 * to write that expression into the generated source rather than perform
 * it — which is why this returns a {@link CodeBlock} rather than a value.
 * </p>
 *
 * <p>
 * A type with no registered parse is one the mapper already carries as a
 * plain string, so the expression is used unchanged.
 * </p>
 *
 * {@snippet :
 *
 * CodeBlock parse = GrpcTextCodecs.parseExpression(TypeName.get(UUID.class), CodeBlock.of("payload.getId()"));
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcTypeMapper
 * @since  0.9.0
 */
final class GrpcTextCodecs {

    /** Names a codec that reads its type through a constructor. */
    private static final String CONSTRUCTOR = "";

    /** The {@code parse} factory every {@code java.time} type is read through. */
    private static final String PARSE = "parse";

    /** How each text-carried type is read back, keyed by its Java type name. */
    private static final Map<String, TextCodec> CODEC_BY_TYPE = buildCodecIndex();

    private GrpcTextCodecs() {

        // Not instantiable
    }

    /**
     * Returns the expression reading the given textual expression back as
     * the target type.
     *
     * @param  javaType   the Java type of the property.
     * @param  expression the expression yielding the carried text.
     * @return            the parse expression, or the input unchanged
     *                    when the type is already a string.
     */
    static CodeBlock parseExpression(final TypeName javaType, final CodeBlock expression) {

        final TextCodec codec = CODEC_BY_TYPE.get(javaType.box().toString());

        if (codec == null) {

            return expression;
        }

        if (codec.readsThroughConstructor()) {

            return CodeBlock.of("new $T($L)", codec.type(), expression);
        }
        return CodeBlock.of("$T.$N($L)", codec.type(), codec.factory(), expression);
    }

    private static Map<String, TextCodec> buildCodecIndex() {

        final Map<String, TextCodec> index = new LinkedHashMap<>();
        put(index, UUID.class, "fromString");
        put(index, BigDecimal.class, CONSTRUCTOR);
        put(index, BigInteger.class, CONSTRUCTOR);
        put(index, LocalDate.class, PARSE);
        put(index, LocalTime.class, PARSE);
        put(index, LocalDateTime.class, PARSE);
        put(index, OffsetDateTime.class, PARSE);
        put(index, ZonedDateTime.class, PARSE);
        put(index, Instant.class, PARSE);
        put(index, URI.class, "create");
        return Collections.unmodifiableMap(index);
    }

    private static void put(final Map<String, TextCodec> index, final Class<?> type, final String factory) {

        final ClassName className = ClassName.get(type);
        index.put(className.toString(), new TextCodec(className, factory));
    }

    /**
     * How one text-carried type is read back into its Java type.
     *
     * @param type    the target type the expression yields.
     * @param factory the static factory, or {@link #CONSTRUCTOR} when the
     *                type is read through a constructor.
     */
    private record TextCodec(ClassName type, String factory) {

        boolean readsThroughConstructor() {

            return CONSTRUCTOR.equals(factory);
        }
    }
}

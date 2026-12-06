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

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * Emits how one property crosses between a Java value and its protobuf
 * field, in both directions.
 *
 * <p>
 * The conversion of a message into the generated entity and into a wire
 * record differ only in where the value lands — a builder call or a
 * constructor argument. What the value is, and whether the caller set it
 * at all, is the same question either way, so it is answered once here
 * rather than twice in two assemblers that could come to disagree.
 * </p>
 *
 * <p>
 * proto3 has no null: an unset string arrives as the empty string and an
 * unset list as an empty one. Such a field is therefore guarded, so
 * "not sent" reads back as {@code null} rather than as an empty value
 * that would overwrite the stored one.
 * </p>
 *
 * {@snippet :
 *
 * CodeBlock value = GrpcFieldCodec.parse(property, CodeBlock.of("payload.getReference()"));
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcModelAssembler
 * @see    GrpcWireAssembler
 * @since  0.9.0
 */
final class GrpcFieldCodec {

    /** Guards a read against a value the Java side left unset. */
    private static final String PRESENT_GUARD = "if ($L != null)";

    /** Reads a value through its type's static {@code valueOf} factory. */
    private static final String VALUE_OF = "$T.valueOf($L)";

    /** Writes a value onto the message builder through its setter. */
    private static final String SET_VALUE = "$N.$N($L)";

    private GrpcFieldCodec() {

        // Not instantiable
    }

    /**
     * Returns whether the field reports "not sent" as an empty value that
     * has to be guarded before it is applied.
     *
     * @param  property the property the field carries.
     * @return          {@code true} for a repeated or string-carried
     *                  field.
     */
    static boolean guarded(final PropertyDescriptor property) {

        final String protoType = GrpcTypeMapper.protoTypeOf(property.type());
        return protoType.startsWith(GrpcTypeMapper.REPEATED) || GrpcTypeMapper.DEFAULT_TYPE.equals(protoType);
    }

    /**
     * Returns the expression reading the field off a message.
     *
     * @param  property the property the field carries.
     * @param  payload  the local holding the message.
     * @return          the getter call.
     */
    static CodeBlock carried(final PropertyDescriptor property, final String payload) {

        return CodeBlock.of("$N.$N()", payload,
            GrpcNames.getter(GrpcProtoRenderer.snakeCase(property.fieldName()), repeated(property)));
    }

    /**
     * Returns the expression turning the carried field into the
     * property's Java value.
     *
     * @param  property the property the field carries.
     * @param  carried  the expression reading the field off the message.
     * @return          the conversion expression.
     */
    static CodeBlock parse(final PropertyDescriptor property, final CodeBlock carried) {

        final CodeBlock parsed;

        if (repeated(property)) {

            parsed = CodeBlock.of("new $T<>($L)", collectionCopy(property.type()), carried);
        } else if (property.isEnum() && property.type() instanceof final ClassName enumType) {

            parsed = CodeBlock.of(VALUE_OF, enumType, carried);
        } else if (GrpcTypeMapper.DEFAULT_TYPE.equals(GrpcTypeMapper.protoTypeOf(property.type()))) {

            parsed = GrpcTextCodecs.parseExpression(property.type(), carried);
        } else {

            parsed = carried;
        }
        return parsed;
    }

    /**
     * Returns the expression yielding the property's Java value, or
     * {@code null} when the caller did not set the field.
     *
     * @param  property the property the field carries.
     * @param  payload  the local holding the message.
     * @return          the value expression.
     */
    static CodeBlock valueOrNull(final PropertyDescriptor property, final String payload) {

        final CodeBlock carried = carried(property, payload);

        if (!guarded(property)) {

            return carried;
        }
        return CodeBlock.of("$L.isEmpty() ? null : $L", carried, parse(property, carried));
    }

    /**
     * Returns the value a constructor argument takes when the message
     * carries nothing for it.
     *
     * <p>
     * A primitive component cannot take {@code null}, so it takes the
     * type's zero instead — the value the same record would hold had its
     * JSON body omitted the member.
     * </p>
     *
     * @param  type the component type.
     * @return      the absent-value expression.
     */
    static CodeBlock absent(final TypeName type) {

        final CodeBlock value;

        if (TypeName.BOOLEAN.equals(type)) {

            value = CodeBlock.of("false");
        } else if (TypeName.BYTE.equals(type) || TypeName.SHORT.equals(type) || TypeName.CHAR.equals(type)) {

            value = CodeBlock.of("($T) 0", type);
        } else if (type.isPrimitive()) {

            value = CodeBlock.of("0");
        } else {

            value = CodeBlock.of("null");
        }
        return value;
    }

    /**
     * Appends the statement writing a Java value onto the message builder.
     *
     * <p>
     * A reference value is guarded, since protobuf rejects {@code null};
     * a primitive one always holds a value and is written as is.
     * </p>
     *
     * @param method   the conversion method being built.
     * @param property the property the field carries.
     * @param builder  the message-builder local.
     * @param read     the expression reading the Java value.
     */
    static void appendWrite(
        final MethodSpec.Builder method, final PropertyDescriptor property, final String builder,
        final CodeBlock read) {

        final boolean repeated = repeated(property);
        final String setter = GrpcNames.setter(GrpcProtoRenderer.snakeCase(property.fieldName()), repeated);
        final CodeBlock value;

        if (!repeated && rendersAsText(property.type())) {

            value = CodeBlock.of(VALUE_OF, String.class, read);
        } else {

            value = read;
        }

        if (property.type().isPrimitive()) {

            method.addStatement(SET_VALUE, builder, setter, value);
            return;
        }
        method.beginControlFlow(PRESENT_GUARD, read).addStatement(SET_VALUE, builder, setter, value).endControlFlow();
    }

    private static boolean repeated(final PropertyDescriptor property) {

        return GrpcTypeMapper.protoTypeOf(property.type()).startsWith(GrpcTypeMapper.REPEATED);
    }

    /**
     * Returns whether the value is something richer than a string in Java
     * that crosses the wire as its text.
     *
     * @param  javaType the Java type of the property.
     * @return          {@code true} when a textual render applies.
     */
    private static boolean rendersAsText(final TypeName javaType) {

        return GrpcTypeMapper.DEFAULT_TYPE.equals(GrpcTypeMapper.protoTypeOf(javaType))
            && !TypeName.get(String.class).equals(javaType.box());
    }

    // A repeated field arrives as a protobuf list; a Set-typed property has to be rebuilt as a set, or the
    // generated call would not compile against the property's declared type.
    private static ClassName collectionCopy(final TypeName type) {

        if (type instanceof final ParameterizedTypeName parameterized
            && ClassName.get(Set.class).equals(parameterized.rawType)) {

            return ClassName.get(LinkedHashSet.class);
        }
        return ClassName.get(ArrayList.class);
    }
}

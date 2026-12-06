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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

/**
 * Emits the conversion between an entity and its protobuf message.
 *
 * <p>
 * proto3 has no null: an absent string is the empty string and an absent
 * number is zero. So the conversion cannot be a blind field-for-field
 * copy — a value the entity leaves unset has to be written as the
 * protobuf default, and a default read back has to become {@code null}
 * again rather than an empty string masquerading as a value.
 * </p>
 *
 * <p>
 * Keeping both directions here rather than inline at each emission site
 * is what stops the read path and the write path from disagreeing about
 * that mapping.
 * </p>
 *
 * {@snippet :
 *
 * GrpcModelAssembler.addToMessage(type, surface);
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcServiceClassGenerator
 * @since  0.9.0
 */
final class GrpcModelAssembler {

    /** The generated method converting an entity into its message. */
    static final String TO_MESSAGE_METHOD = "toMessage";

    /** The generated method converting a message into its entity. */
    static final String TO_MODEL_METHOD = "toModel";

    /** The entity parameter of the conversion method. */
    private static final String ENTITY = "entity";

    /** The message builder local of the conversion method. */
    private static final String BUILDER = "message";

    /** The entity builder local of the reverse conversion method. */
    private static final String MODEL_BUILDER = "model";

    /** The payload local a write procedure reads its fields from. */
    private static final String PAYLOAD = "payload";

    /** Guards a read against a value the entity left unset. */
    private static final String PRESENT_GUARD = "if ($N.$N() != null)";

    /** Assigns a converted value to a builder property. */
    private static final String ASSIGNMENT = "$N.$N($L)";

    /** Closes a conversion method by building its accumulated builder. */
    private static final String RETURN_BUILT = "return $N.build()";

    private GrpcModelAssembler() {

        // Not instantiable
    }

    /**
     * Adds the method converting an entity into its protobuf message.
     *
     * @param type    the service implementation being built.
     * @param surface the entity's gRPC surface.
     */
    static void addToMessage(final TypeSpec.Builder type, final GrpcSurface surface) {

        final ClassName messageType = GrpcNames.messageType(surface);
        final ClassName entityType = surface.metadata().entityTypeName();

        final MethodSpec.Builder method = MethodSpec.methodBuilder(TO_MESSAGE_METHOD)
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
            .returns(messageType)
            .addParameter(entityType, ENTITY, Modifier.FINAL)
            .addStatement("final $T.Builder $N = $T.newBuilder()", messageType, BUILDER, messageType)
            .addStatement("$N.$N($T.encode($N.getId()))", BUILDER, GrpcNames.setter(GrpcProtoRenderer.ID_FIELD, false),
                GrpcClassNames.GRPC_ID_CODEC, ENTITY);

        for (final PropertyDescriptor property: surface.scalarProperties()) {

            appendScalarRead(method, property);
        }

        for (final PropertyDescriptor property: surface.linkedRelationships()) {

            appendLinkRead(method, property);
        }
        type.addMethod(method.addStatement(RETURN_BUILT, BUILDER).build());
    }

    /**
     * Adds the method converting a protobuf message into an entity.
     *
     * <p>
     * Emitted only for the client-streaming batch procedure, whose rows
     * are converted inside a lambda where the inline builder the unary
     * writes use has nowhere to live.
     * </p>
     *
     * @param type    the service implementation being built.
     * @param surface the entity's gRPC surface.
     */
    static void addToModel(final TypeSpec.Builder type, final GrpcSurface surface) {

        final ClassName messageType = GrpcNames.messageType(surface);
        final ClassName entityType = surface.metadata().entityTypeName();

        final MethodSpec.Builder method = MethodSpec.methodBuilder(TO_MODEL_METHOD)
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
            .returns(entityType)
            .addParameter(messageType, PAYLOAD, Modifier.FINAL)
            .addStatement("final $T.Builder $N = $T.builder()", entityType, MODEL_BUILDER, entityType);
        appendFieldAssignments(method, surface, MODEL_BUILDER);
        type.addMethod(method.addStatement(RETURN_BUILT, MODEL_BUILDER).build());
    }

    /**
     * Appends the assignments filling an entity builder from the
     * request's payload message.
     *
     * <p>
     * Only a field the caller actually set is applied. protobuf reports
     * an unset string as empty, so writing it through unconditionally
     * would turn "leave this alone" into "clear this".
     * </p>
     *
     * @param method  the procedure being built.
     * @param surface the entity's gRPC surface.
     * @param builder the entity-builder local to fill.
     */
    static
        void appendFieldAssignments(final MethodSpec.Builder method, final GrpcSurface surface, final String builder) {

        for (final PropertyDescriptor property: surface.scalarProperties()) {

            appendScalarWrite(method, property, builder);
        }
    }

    private static void appendScalarRead(final MethodSpec.Builder method, final PropertyDescriptor property) {

        final String accessor = GetterNames.toGetterName(property.fieldName(), property.type());
        GrpcFieldCodec.appendWrite(method, property, BUILDER, CodeBlock.of("$N.$N()", ENTITY, accessor));
    }

    private static void appendLinkRead(final MethodSpec.Builder method, final PropertyDescriptor property) {

        final String field = property.fieldName();
        final String setter = GrpcNames.setter(GrpcProtoRenderer.snakeCase(field) + "_id", false);
        final String accessor = GetterNames.toGetterName(field, property.type());

        method.beginControlFlow(PRESENT_GUARD, ENTITY, accessor)
            .addStatement("$N.$N($T.encode($N.$N().getId()))", BUILDER, setter, GrpcClassNames.GRPC_ID_CODEC, ENTITY,
                accessor)
            .endControlFlow();
    }

    private static void appendScalarWrite(
        final MethodSpec.Builder method, final PropertyDescriptor property, final String builder) {

        final CodeBlock carried = GrpcFieldCodec.carried(property, PAYLOAD);

        if (!GrpcFieldCodec.guarded(property)) {

            method.addStatement(ASSIGNMENT, builder, property.fieldName(), carried);
            return;
        }
        // Applied only when the caller set it: protobuf reports an unset string or list as empty, so an
        // unguarded write would turn "leave this alone" into "clear this".
        method.beginControlFlow("if (!$L.isEmpty())", carried)
            .addStatement(ASSIGNMENT, builder, property.fieldName(), GrpcFieldCodec.parse(property, carried))
            .endControlFlow();
    }
}

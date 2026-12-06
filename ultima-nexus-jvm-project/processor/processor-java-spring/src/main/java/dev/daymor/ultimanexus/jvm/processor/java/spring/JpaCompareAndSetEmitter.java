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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Emits the JPA compare-and-set write, {@code updateByIdIf}, of a generated
 * output port or persistence adapter.
 *
 * <p>
 * The row is locked and written through {@code JpaConditionalWriter}, which
 * carries the caller's condition into the locking read: the repository offers
 * no locking read that also carries a condition. Every port shares one
 * signature — the identifier, the condition, the replacement, and an
 * {@code Optional} of the written model — so the two generators cannot drift
 * apart.
 * </p>
 *
 * {@snippet :
 *
 * builder.addMethod(JpaCompareAndSetEmitter.entityModel(metadata, references, "entityManager"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JpaCompareAndSetEmitter {

    /** Pins the replacement to the addressed id. */
    private static final String PIN_ID = "final $T $N = $N.toBuilder().id($N).build()";

    /** The identifier parameter of the entity-model write. */
    private static final String ID_PARAM = "id";

    /** The replacement parameter of the entity-model write. */
    private static final String MODEL_PARAM = "model";

    /** The local holding the replacement the entity-model write stores. */
    private static final String REPLACEMENT_LOCAL = "replacement";

    /** The lambda parameter holding the row the write locked. */
    private static final String LOCKED_LOCAL = "locked";

    private JpaCompareAndSetEmitter() {

        // Not instantiable
    }

    /**
     * The signature every compare-and-set write shares, ready for its body.
     *
     * @param  idType     the identifier type.
     * @param  idParam    the identifier parameter's name.
     * @param  modelType  the model the port writes and answers.
     * @param  modelParam the replacement parameter's name.
     * @return            the method, without its body.
     */
    static MethodSpec.Builder signature(
        final TypeName idType, final String idParam, final TypeName modelType, final String modelParam) {

        return MethodSpec.methodBuilder(CompareAndSetSurface.METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, modelType))
            .addParameter(finalParameter(idType, idParam))
            .addParameter(finalParameter(SpringClassNames.FILTER_REQUEST, CompareAndSetSurface.EXPECTED_PARAM))
            .addParameter(finalParameter(modelType, modelParam));
    }

    /**
     * The signature of the field-selecting write: the replacement's signature plus the names to write.
     *
     * @param  idType     the id type.
     * @param  idParam    the id parameter's name.
     * @param  modelType  the model type the port speaks.
     * @param  modelParam the model parameter's name.
     * @return            the method builder, annotated {@code @Override}.
     */
    static MethodSpec.Builder fieldsSignature(
        final TypeName idType, final String idParam, final TypeName modelType, final String modelParam) {

        return MethodSpec.methodBuilder(CompareAndSetSurface.FIELDS_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, modelType))
            .addParameter(finalParameter(idType, idParam))
            .addParameter(finalParameter(SpringClassNames.FILTER_REQUEST, CompareAndSetSurface.EXPECTED_PARAM))
            .addParameter(finalParameter(modelType, modelParam))
            .addParameter(finalParameter(ParameterizedTypeName.get(SpringClassNames.SET, ClassName.get(String.class)),
                CompareAndSetSurface.FIELDS_PARAM));
    }

    /**
     * The field-selecting write of an adapter whose model is the entity.
     *
     * @param  metadata      the entity metadata.
     * @param  entityManager the entity manager field's name.
     * @return               the method.
     */
    static MethodSpec fieldsEntityModel(final EntityMetadata metadata, final String entityManager) {

        final ClassName entityType = metadata.entityTypeName();

        return fieldsSignature(metadata.boxedIdType(), ID_PARAM, entityType, MODEL_PARAM)
            .addStatement(PIN_ID, entityType, REPLACEMENT_LOCAL, MODEL_PARAM, ID_PARAM)
            .addStatement("return $T.updateFieldsIf($N, $T.class, $N, $N, $N, $N)",
                SpringClassNames.JPA_CONDITIONAL_WRITER, entityManager, entityType, ID_PARAM,
                CompareAndSetSurface.EXPECTED_PARAM, REPLACEMENT_LOCAL, CompareAndSetSurface.FIELDS_PARAM)
            .build();
    }

    /**
     * The write of an output port whose model is the JPA entity itself: the
     * replacement, given the addressed identifier and — for a versioned entity —
     * the locked row's version, is merged over the locked row.
     *
     * @param  metadata      the entity metadata.
     * @param  references    how the entity's references are resolved before it is written.
     * @param  entityManager the port's entity-manager field.
     * @return               the method.
     */
    static MethodSpec entityModel(
        final EntityMetadata metadata, final JpaReferenceWrites references, final String entityManager) {

        final ClassName entityType = metadata.entityTypeName();
        final CodeBlock merged;

        if (metadata.versioned()) {

            merged = CodeBlock.of("$N.toBuilder().version($N.getVersion()).build()", REPLACEMENT_LOCAL, LOCKED_LOCAL);
        } else {

            merged = CodeBlock.of("$N", REPLACEMENT_LOCAL);
        }
        return signature(metadata.boxedIdType(), ID_PARAM, entityType, MODEL_PARAM)
            .addStatement(PIN_ID, entityType, REPLACEMENT_LOCAL, MODEL_PARAM, ID_PARAM)
            .addStatement("return $T.updateIf($N, $T.class, $N, $N, $N, $N -> $N.merge($L))",
                SpringClassNames.JPA_CONDITIONAL_WRITER, entityManager, entityType, ID_PARAM,
                CompareAndSetSurface.EXPECTED_PARAM, REPLACEMENT_LOCAL, LOCKED_LOCAL, entityManager,
                references.wrap(merged))
            .build();
    }

    private static ParameterSpec finalParameter(final TypeName type, final String name) {

        return ParameterSpec.builder(type, name).addModifiers(Modifier.FINAL).build();
    }
}

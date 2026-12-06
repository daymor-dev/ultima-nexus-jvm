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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.concurrent.Flow;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the compare-and-set write of a generated reactive R2DBC output
 * adapter: the writer field, its construction, and {@code updateByIdIf}.
 *
 * <p>
 * The method hands the store a single conditional statement through
 * {@code R2dbcConditionalWriter}. An owned entity's condition is first narrowed
 * to the caller's scope with the same composition every other owned read and
 * write uses, so the scope and the condition are checked together, in the
 * statement that writes.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcConditionalWriteEmitter conditional = new R2dbcConditionalWriteEmitter(ownership, readScope, audit);
 * builder.addField(conditional.field()).addMethod(conditional.method(idType));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class R2dbcConditionalWriteEmitter {

    /** The injected writer field name. */
    static final String FIELD_NAME = "conditionalWriter";

    /** The generated method name. */
    private static final String METHOD_NAME = "updateByIdIf";

    /** The generated field-selecting method name. */
    private static final String FIELDS_METHOD_NAME = "updateFieldsByIdIf";

    /** The field-selection parameter name. */
    private static final String FIELDS_PARAM = "fields";

    /** The id parameter name. */
    private static final String ID_PARAM = "id";

    /** The condition parameter name. */
    private static final String EXPECTED_PARAM = "expected";

    /** The replacement parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The statement returning a publisher as a flow. */
    private static final String RETURN_FLOW = "return $T.toFlow($L)";

    /** The replacement pinned to the addressed id: the entity every write of the method stores. */
    private static final String PINNED_MODEL = "model.toBuilder().id(id).build()";

    /** Emits the owner narrowing the condition joins. */
    private final R2dbcOwnershipEmitter ownership;

    /** Checks the references the replacement carries are readable. */
    private final R2dbcReferenceScope readScope;

    /** Emits the audit stamping of the replacement. */
    private final R2dbcAuditStampEmitter audit;

    /** Emits the write of the collections the store does not map. */
    private final R2dbcCollectionLinks collections;

    /**
     * Creates an emitter for the entity's declared ownership.
     *
     * @param ownershipEmitter the entity's ownership emitter.
     * @param referenceScope   the entity's reference read-scope check.
     * @param auditStamp       the entity's audit stamping.
     * @param collectionLinks  the entity's collections the store does not map.
     */
    R2dbcConditionalWriteEmitter(
        final R2dbcOwnershipEmitter ownershipEmitter, final R2dbcReferenceScope referenceScope,
        final R2dbcAuditStampEmitter auditStamp, final R2dbcCollectionLinks collectionLinks) {

        this.collections = collectionLinks;
        this.ownership = ownershipEmitter;
        this.readScope = referenceScope;
        this.audit = auditStamp;
    }

    /**
     * The writer field.
     *
     * @return the field specification.
     */
    FieldSpec field() {

        return FieldSpec.builder(writerType(), FIELD_NAME, Modifier.PRIVATE, Modifier.FINAL).build();
    }

    /**
     * The constructor statement creating the writer.
     *
     * @param  templateField the template field the writer runs through.
     * @param  standing      the standing-criteria argument that confines the writer to the visible rows of a
     *                       soft-deleting entity, or an empty block.
     * @return               the statement.
     */
    CodeBlock initializer(final String templateField, final CodeBlock standing) {

        return CodeBlock.of("this.$N = new $T<>($N, $T.class$L)", FIELD_NAME, R2dbcClassNames.R2DBC_CONDITIONAL_WRITER,
            templateField, ownership.entityType(), standing);
    }

    /**
     * The {@code updateByIdIf} implementation.
     *
     * @param  idType the entity's id type.
     * @return        the method specification.
     */
    MethodSpec method(final TypeName idType) {

        return build(METHOD_NAME, idType, false);
    }

    /**
     * The {@code updateFieldsByIdIf} implementation: the same statement shape, naming the columns it sets.
     *
     * @param  idType the entity's id type.
     * @return        the method specification.
     */
    MethodSpec fieldsMethod(final TypeName idType) {

        return build(FIELDS_METHOD_NAME, idType, true);
    }

    private MethodSpec build(final String name, final TypeName idType, final boolean byFields) {

        final ClassName entityType = ownership.entityType();
        final MethodSpec.Builder method = MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(Flow.Publisher.class), entityType));

        if (ownership.applies()) {

            method.addParameter(ownership.scopeParameter());
        }
        method.addParameter(finalParameter(idType, ID_PARAM))
            .addParameter(finalParameter(SpringClassNames.FILTER_REQUEST, EXPECTED_PARAM))
            .addParameter(finalParameter(entityType, MODEL_PARAM));

        final String replacement = audit.entity(PINNED_MODEL);
        final CodeBlock write;

        if (byFields) {

            method.addParameter(finalParameter(
                ParameterizedTypeName.get(SpringClassNames.SET, ClassName.get(String.class)), FIELDS_PARAM));
            write = CodeBlock.of("$N.updateFieldsIf($L, $L, $L)", FIELD_NAME, replacement, audit.touching(FIELDS_PARAM),
                condition());
        } else {

            write = CodeBlock.of("$N.updateIf($L, $L)", FIELD_NAME, replacement, condition());
        }

        final CodeBlock stamped = audit.stamped(PINNED_MODEL, readScope.guardedUnlessParty(MODEL_PARAM,
            R2dbcOwnershipEmitter.SCOPE_PARAM, ownership.reach(reachFilter(), write, false)));

        // The named columns of a field-selecting write are all it stores; the collections ride on a replacement.
        if (byFields) {

            return method.addStatement(RETURN_FLOW, ReactorClassNames.REACTOR_FLOW, stamped).build();
        }
        return method
            .addStatement(RETURN_FLOW, ReactorClassNames.REACTOR_FLOW,
                collections.after(stamped, ID_PARAM, MODEL_PARAM))
            .build();
    }

    private @Nullable String reachFilter() {

        if (ownership.applies()) {

            return EXPECTED_PARAM;
        }

        return null;
    }

    private CodeBlock condition() {

        if (ownership.applies()) {

            return ownership.narrowedCriteria(EXPECTED_PARAM);
        }

        return CodeBlock.of("$T.toCriteria($N)", R2dbcClassNames.RELATIONAL_CRITERIA_FACTORY, EXPECTED_PARAM);
    }

    private static ParameterSpec finalParameter(final TypeName type, final String name) {

        return ParameterSpec.builder(type, name).addModifiers(Modifier.FINAL).build();
    }

    private TypeName writerType() {

        return ParameterizedTypeName.get(R2dbcClassNames.R2DBC_CONDITIONAL_WRITER, ownership.entityType());
    }
}

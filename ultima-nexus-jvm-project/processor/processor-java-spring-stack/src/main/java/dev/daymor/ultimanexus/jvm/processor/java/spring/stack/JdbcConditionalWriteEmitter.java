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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.java.spring.CompareAndSetSurface;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the compare-and-set write of a generated Spring Data JDBC output
 * adapter: the writer field, its construction, and {@code updateByIdIf}.
 *
 * <p>
 * The method hands the replacement and the caller's condition to the runtime
 * {@code JdbcConditionalWriter}, which locks the row only while it matches and
 * then writes it through the aggregate template. An owned entity's write also
 * passes the caller's writable scope, which joins the same locking read — the
 * scope and the condition are decided together, not checked one after the
 * other.
 * </p>
 *
 * {@snippet :
 *
 * JdbcConditionalWriteEmitter conditional = new JdbcConditionalWriteEmitter(ownership, references, entityType, audit);
 * builder.addField(conditional.field()).addMethod(conditional.method(idType, domainType, mapperField));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JdbcConditionalWriteEmitter {

    /** The writer field name. */
    static final String FIELD_NAME = "conditionalWriter";

    /** The id parameter name. */
    private static final String ID_PARAM = "id";

    /** The generated field-selecting method name. */
    private static final String FIELDS_METHOD = "updateFieldsByIdIf";

    /** The field-selection parameter name. */
    private static final String FIELDS_PARAM = "fields";

    /** The replacement parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The closing call of the entity builder chain. */
    private static final String BUILD_CALL = ".build()";

    /** The local holding the replacement as an entity. */
    private static final String ENTITY_LOCAL = "entity";

    /** Emits the owner narrowing the write joins. */
    private final JdbcOwnershipEmitter ownership;

    /** Emits the read-scope check of the references the replacement carries. */
    private final JdbcReferenceScope references;

    /** The mapped entity the writer writes. */
    private final ClassName entityType;

    /** Emits the audit stamping of the replacement. */
    private final AuditStampEmitter audit;

    /** Emits the write of the collections stored outside the aggregate. */
    private final JdbcCollectionLinks collections;

    /**
     * Creates an emitter for one entity.
     *
     * @param ownershipEmitter the entity's ownership emitter.
     * @param referenceScope   the entity's reference read-scope check.
     * @param entity           the mapped entity type.
     * @param auditStamp       the entity's audit stamping.
     * @param collectionLinks  the entity's collections stored outside the aggregate.
     */
    JdbcConditionalWriteEmitter(
        final JdbcOwnershipEmitter ownershipEmitter, final JdbcReferenceScope referenceScope, final ClassName entity,
        final AuditStampEmitter auditStamp, final JdbcCollectionLinks collectionLinks) {

        this.collections = collectionLinks;
        this.ownership = ownershipEmitter;
        this.references = referenceScope;
        this.entityType = entity;
        this.audit = auditStamp;
    }

    /**
     * The writer field.
     *
     * @return the field specification.
     */
    FieldSpec field() {

        return FieldSpec
            .builder(ParameterizedTypeName.get(JdbcStackClassNames.JDBC_CONDITIONAL_WRITER, entityType), FIELD_NAME,
                Modifier.PRIVATE, Modifier.FINAL)
            .build();
    }

    /**
     * The constructor statement creating the writer.
     *
     * @param  templateParam the constructor's aggregate-template parameter.
     * @param  jdbcParam     the constructor's named-parameter operations
     *                       parameter.
     * @param  confined      whether the writer must leave a soft-deleted row unmatched.
     * @param  tenancy       the call confining the writer to the current tenant, empty when nothing is.
     * @return               the statement.
     */
    CodeBlock initializer(
        final String templateParam, final String jdbcParam, final boolean confined, final CodeBlock tenancy) {

        if (confined) {

            return CodeBlock.of("this.$N = $T.confinedToVisible($N, $N, $T.class)$L", FIELD_NAME,
                JdbcStackClassNames.JDBC_CONDITIONAL_WRITER, templateParam, jdbcParam, entityType, tenancy);
        }
        return CodeBlock.of("this.$N = new $T<>($N, $N, $T.class)$L", FIELD_NAME,
            JdbcStackClassNames.JDBC_CONDITIONAL_WRITER, templateParam, jdbcParam, entityType, tenancy);
    }

    /**
     * The {@code updateByIdIf} implementation.
     *
     * @param  idType      the entity's id type.
     * @param  domainType  the domain model type the port speaks.
     * @param  mapperField the entity mapper field, or {@code null} when the domain model is the entity.
     * @return             the method specification.
     */
    MethodSpec method(final TypeName idType, final ClassName domainType, final @Nullable String mapperField) {

        return build(CompareAndSetSurface.METHOD, idType, domainType, mapperField, false);
    }

    /**
     * The {@code updateFieldsByIdIf} implementation: the same locking read, writing only the named properties.
     *
     * @param  idType      the entity's id type.
     * @param  domainType  the domain model type the port speaks.
     * @param  mapperField the entity mapper field, or {@code null} when the domain model is the entity.
     * @return             the method specification.
     */
    MethodSpec fieldsMethod(final TypeName idType, final ClassName domainType, final @Nullable String mapperField) {

        return build(FIELDS_METHOD, idType, domainType, mapperField, true);
    }

    private MethodSpec build(
        final String name, final TypeName idType, final ClassName domainType, final @Nullable String mapperField,
        final boolean byFields) {

        final CodeBlock.Builder code = CodeBlock.builder();
        final CodeBlock written;
        code.add(audit.mark());

        if (mapperField == null) {

            code.addStatement("final $T $N = $N.toBuilder().id($N)" + audit.stamp() + BUILD_CALL, entityType,
                ENTITY_LOCAL, MODEL_PARAM, ID_PARAM);
            written = CodeBlock.of("");
        } else {

            code.addStatement("final $T $N = $N.toEntity($N).toBuilder().id($N)" + audit.stamp() + BUILD_CALL,
                entityType, ENTITY_LOCAL, mapperField, MODEL_PARAM, ID_PARAM);
            written = CodeBlock.of(".map($N::toDomain)", mapperField);
        }
        code.add(references.checks(ENTITY_LOCAL));
        final MethodSpec.Builder method = MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, domainType))
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, CompareAndSetSurface.EXPECTED_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec.builder(domainType, MODEL_PARAM).addModifiers(Modifier.FINAL).build());

        if (byFields) {

            method.addParameter(ParameterSpec
                .builder(ParameterizedTypeName.get(SpringClassNames.SET, ClassName.get(String.class)), FIELDS_PARAM)
                .addModifiers(Modifier.FINAL)
                .build());
            code.addStatement("return $N.updateFieldsIf($N, $L, $N$L)$L", FIELD_NAME, ENTITY_LOCAL,
                audit.touching(FIELDS_PARAM), CompareAndSetSurface.EXPECTED_PARAM, scope(), written);
        } else {

            appendUpdateIf(code, written);
        }
        return method.addCode(code.build()).build();
    }

    // The collections are written only for a replacement that took effect: a failed precondition or a row out of
    // scope completes empty and leaves the links as they were.
    private void appendUpdateIf(final CodeBlock.Builder code, final CodeBlock written) {

        if (!collections.applies()) {

            code.addStatement("return $N.updateIf($N, $N$L)$L", FIELD_NAME, ENTITY_LOCAL,
                CompareAndSetSurface.EXPECTED_PARAM, scope(), written);
            return;
        }
        code.addStatement("final var replaced = $N.updateIf($N, $N$L)$L", FIELD_NAME, ENTITY_LOCAL,
            CompareAndSetSurface.EXPECTED_PARAM, scope(), written)
            .addStatement("replaced.ifPresent(stored -> $L)", collections.callInline(ID_PARAM))
            .addStatement("return replaced");
    }

    private CodeBlock scope() {

        if (ownership.applies()) {

            return ownership.conditionalScope();
        }
        return CodeBlock.of("");
    }
}

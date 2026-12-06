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

import java.util.List;
import java.util.Locale;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the {@code {Entity}OwnerEraser} bean that erases an owner's rows of one
 * {@code @OwnedBy} entity, so the application-wide erasure can cover the entity
 * without anyone listing its table.
 *
 * <p>
 * One class per owned entity, written against the store that keeps it: the JPA
 * entity manager (the mapping's own cascades run), Spring Data JDBC's aggregate
 * operations, a jOOQ {@code DELETE}, or R2DBC with the rows that depend on the
 * owned ones deleted first. Each delegates to a framework runtime helper that
 * narrows by the same owner predicate the entity's reads use, so the erasure
 * cannot disagree with what the owner can see.
 * </p>
 *
 * <p>
 * An owned entity referencing another owned entity declares that it must be erased
 * first; the aggregating bean orders the erasers by those declarations.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = OwnerEraserGenerator.jpa(metadata, processorName);
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.application.contract.security.OwnedEntityEraser
 * @since  0.9.0
 */
final class OwnerEraserGenerator {

    /** The generated class-name suffix. */
    static final String SUFFIX = "OwnerEraser";

    /** The field of the R2DBC eraser that reaches the parents an owned-through entity hangs off. */
    static final String PARENT_REACH = "parentReach";

    /** Assigns a constructor parameter to the field of the same name. */
    static final String ASSIGNMENT = "this.$N = $N";

    /** The template field of the R2DBC eraser. */
    static final String TEMPLATE = "template";

    /** The owner parameter's name. */
    static final String OWNER_PARAM = "owner";

    /** The parameter, and field, holding the request's tenant of a tenant-scoped entity's eraser. */
    static final String TENANT_CONTEXT_PARAM = "tenantContext";

    /** The name of the aggregate-operations parameter of a JDBC eraser. */
    private static final String OPERATIONS_PARAM = "operations";

    /** The name of the SQL-operations parameter of a JDBC eraser. */
    private static final String JDBC_PARAM = "jdbc";

    /** The security-contract package holding the SPI types. */
    private static final String SECURITY_CONTRACT_PKG = "dev.daymor.ultimanexus.jvm.application.contract.security";

    /** The blocking eraser SPI. */
    private static final ClassName ERASER = ClassName.get(SECURITY_CONTRACT_PKG, "OwnedEntityEraser");

    /** The reactive eraser SPI. */
    private static final ClassName REACTIVE_ERASER = ClassName.get(SECURITY_CONTRACT_PKG, "ReactiveOwnedEntityEraser");

    /** The registry of declared ownership policies. */
    private static final ClassName REGISTRY = ClassName.get(SECURITY_CONTRACT_PKG, "OwnershipRegistry");

    /** The ownership policy of an entity. */
    private static final ClassName POLICY = ClassName.get(SECURITY_CONTRACT_PKG, "OwnershipPolicy");

    /** The JPA erasure helper. */
    private static final ClassName JPA_ERASURE
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter", "JpaOwnerErasure");

    /** The JDBC owned-row helper, which also deletes. */
    private static final ClassName JDBC_ROWS
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.jdbc", "JdbcOwnedRows");

    /** The entity-manager field of the JPA eraser. */
    private static final String MANAGER = "manager";

    /** The registry field of the JPA eraser. */
    private static final String REGISTRY_FIELD = "registry";

    /** The DSL-context field of the jOOQ eraser. */
    private static final String DSL = "dsl";

    private OwnerEraserGenerator() {

        // Not instantiable
    }

    /**
     * Appends the eraser of an owned entity, written against the store that keeps
     * its rows; a no-op for an entity that is not owned.
     *
     * <p>
     * Follows the same store precedence as the output adapter, so the eraser
     * addresses exactly the store the adapter does.
     * </p>
     *
     * @param sink          the destination list of Java files.
     * @param metadata      the entity metadata.
     * @param processorName the invoking processor.
     * @param jooq          where jOOQ's generated {@code Tables} class lives, or {@code null} when the
     *                      jOOQ adapter is not emitted in this round.
     * @param storeFile     the entity's declared {@code @StoreFile} attachments, whose files the eraser removes
     *                      with the rows they hang off.
     */
    static void appendTo(
        final List<JavaFile> sink, final EntityMetadata metadata, final String processorName,
        final @Nullable ClassName jooq, final StoreFileConfigs storeFile) {

        if (!metadata.owned()) {

            return;
        }
        final OwnerEraserAttachments blocking = OwnerEraserAttachments.of(metadata, storeFile, false);

        if (metadata.adapterPlan().hasJooqOutput()) {

            // Null only in the schema-extraction pass, where the jOOQ adapter is withheld too because Tables does not
            // exist yet; the full pass resolves the package unconditionally and emits adapter and eraser together.
            if (jooq != null) {

                sink.add(jooq(metadata, processorName, jooq, blocking));
            }
        } else if (metadata.adapterPlan().hasJdbcOutput()) {

            sink.add(jdbc(metadata, processorName, blocking));
        } else if (metadata.adapterPlan().hasR2dbcOutput()) {

            sink.add(r2dbc(metadata, processorName, OwnerEraserAttachments.of(metadata, storeFile, true)));
        } else if (metadata.adapterPlan().hasJpaOutput()) {

            sink.add(jpa(metadata, processorName, blocking));
        }
    }

    /**
     * Builds the eraser for an owned JPA entity.
     *
     * @param  metadata      the entity metadata.
     * @param  processorName the invoking processor.
     * @param  attachments   the attachments whose files go with the rows.
     * @return               the generated file.
     */
    static JavaFile jpa(
        final EntityMetadata metadata, final String processorName, final OwnerEraserAttachments attachments) {

        final CodeBlock erasure = CodeBlock.of("$T.erase($N, $T.class, $N.policyFor($S).orElseThrow(), $N$L)",
            JPA_ERASURE, MANAGER, metadata.entityTypeName(), REGISTRY_FIELD, metadata.entitySimpleName(), OWNER_PARAM,
            OwnerEraserRelations.selfReferenceArguments(metadata));
        final CodeBlock ids = CodeBlock.of("$T.ownedIds($N, $T.class, $T.class, $N.policyFor($S).orElseThrow(), $N)",
            JPA_ERASURE, MANAGER, metadata.entityTypeName(), metadata.boxedIdType(), REGISTRY_FIELD,
            metadata.entitySimpleName(), OWNER_PARAM);
        final MethodSpec erase
            = erase(TypeName.LONG).addCode(attachments.erasing(metadata.boxedIdType(), ids, erasure)).build();
        final TypeSpec.Builder type
            = blocking(metadata, processorName).addField(field(SpringClassNames.ENTITY_MANAGER, MANAGER))
                .addField(field(REGISTRY, REGISTRY_FIELD))
                .addMethod(attachments.constructor(param(SpringClassNames.ENTITY_MANAGER, MANAGER),
                    param(REGISTRY, REGISTRY_FIELD)))
                .addMethod(erase);
        attachments.addFields(type);

        return file(metadata, type);
    }

    /**
     * Builds the eraser for an owned Spring Data JDBC entity.
     *
     * @param  metadata      the entity metadata.
     * @param  processorName the invoking processor.
     * @param  attachments   the attachments whose files go with the rows.
     * @return               the generated file.
     */
    static JavaFile jdbc(
        final EntityMetadata metadata, final String processorName, final OwnerEraserAttachments attachments) {

        final ParameterizedTypeName rows = ParameterizedTypeName.get(JDBC_ROWS, metadata.entityTypeName());
        final boolean schemaScoped
            = metadata.tenantScope().enabled() && !metadata.tenantScope().emitsDiscriminatorColumn();
        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);
        final CodeBlock confinement;

        if (schemaScoped) {

            // The statements run on the tenant's routed connection; they are guarded so none runs with no tenant
            // bound.
            constructor.addParameter(param(JdbcStackClassNames.JDBC_AGGREGATE_OPERATIONS, "tenantOperations"))
                .addParameter(param(JdbcStackClassNames.NAMED_JDBC_OPERATIONS, "tenantJdbc"))
                .addParameter(param(JdbcStackClassNames.TENANT_CONTEXT, TENANT_CONTEXT_PARAM))
                .addStatement("final $T tenancy = $T.schema($N)", JdbcStackClassNames.JDBC_TENANCY,
                    JdbcStackClassNames.JDBC_TENANCY, TENANT_CONTEXT_PARAM)
                .addStatement("final $T operations = tenancy.confine(tenantOperations)",
                    JdbcStackClassNames.JDBC_AGGREGATE_OPERATIONS)
                .addStatement("final $T jdbc = tenancy.confine(tenantJdbc)", JdbcStackClassNames.NAMED_JDBC_OPERATIONS);
            confinement = CodeBlock.of(".confinedTo(tenancy)");
        } else if (metadata.tenantScope().emitsDiscriminatorColumn()) {

            // An owner's rows of a tenant-scoped entity are erased within the request's tenant only.
            constructor.addParameter(param(JdbcStackClassNames.JDBC_AGGREGATE_OPERATIONS, OPERATIONS_PARAM))
                .addParameter(param(JdbcStackClassNames.NAMED_JDBC_OPERATIONS, JDBC_PARAM))
                .addParameter(param(JdbcStackClassNames.TENANT_CONTEXT, TENANT_CONTEXT_PARAM));
            confinement
                = CodeBlock.of(".confinedTo($T.of($N))", JdbcStackClassNames.JDBC_TENANCY, TENANT_CONTEXT_PARAM);
        } else {

            constructor.addParameter(param(JdbcStackClassNames.JDBC_AGGREGATE_OPERATIONS, OPERATIONS_PARAM))
                .addParameter(param(JdbcStackClassNames.NAMED_JDBC_OPERATIONS, JDBC_PARAM));
            confinement = CodeBlock.of("");
        }

        if (metadata.ownership().derived()) {

            final ClassName parentEntity = metadata.ownerParentReference()
                .map(reference -> reference.relationship().targetEntityType())
                .orElseThrow();

            constructor.addParameter(param(REGISTRY, REGISTRY_FIELD))
                .addStatement("final $T parent = $N.policyFor($S).orElseThrow()", POLICY, REGISTRY_FIELD,
                    metadata.entitySimpleName())
                .addStatement(
                    "this.rows = $T.throughParent(operations, jdbc, $T.class, $T.class, $S, "
                        + "parent.ownerProperty(), parent.publishedProperty())$L",
                    JDBC_ROWS, metadata.entityTypeName(), parentEntity, metadata.ownership().through(), confinement);
        } else {

            constructor.addStatement("this.rows = new $T<>(operations, jdbc, $T.class, $S, $S)$L", JDBC_ROWS,
                metadata.entityTypeName(), metadata.ownership().ownerProperty(),
                metadata.ownership().publishedProperty(), confinement);
        }
        attachments.assignTo(constructor);
        final CodeBlock erasure = CodeBlock.of("rows.eraseOwnedBy($N$L)", OWNER_PARAM,
            OwnerEraserRelations.selfReferenceArguments(metadata));
        final CodeBlock ids = CodeBlock.of("rows.ownedIds($N, $T.class)", OWNER_PARAM, metadata.boxedIdType());
        final TypeSpec.Builder type = blocking(metadata, processorName).addField(field(rows, "rows"))
            .addMethod(constructor.build())
            .addMethod(erase(TypeName.LONG).addCode(attachments.erasing(metadata.boxedIdType(), ids, erasure)).build());
        attachments.addFields(type);

        return file(metadata, type);
    }

    /**
     * Builds the eraser for an owned jOOQ entity.
     *
     * @param  metadata      the entity metadata.
     * @param  processorName the invoking processor.
     * @param  tablesType    the code generator's {@code Tables} class.
     * @param  attachments   the attachments whose files go with the rows.
     * @return               the generated file.
     */
    static JavaFile jooq(
        final EntityMetadata metadata, final String processorName, final ClassName tablesType,
        final OwnerEraserAttachments attachments) {

        final String table = NamingConventions.toSnakeCase(metadata.entitySimpleName()).toUpperCase(Locale.ROOT);
        final String ownerMember
            = NamingConventions.toSnakeCase(metadata.ownership().ownerProperty()).toUpperCase(Locale.ROOT);
        final MethodSpec erase = erase(TypeName.LONG)
            .addCode(JooqOwnerEraserParts.erasure(metadata, tablesType, table, ownerMember, attachments))
            .build();
        final TypeSpec.Builder type
            = blocking(metadata, processorName).addField(field(JooqClassNames.DSL_CONTEXT, DSL));

        if (metadata.tenantScope().enabled() && !metadata.tenantScope().emitsDiscriminatorColumn()) {

            // Under the schema strategy the statements run on the tenant's routed connection; the context refuses
            // to lend one while no tenant is bound.
            final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(param(JooqClassNames.DSL_CONTEXT, DSL))
                .addParameter(param(JdbcStackClassNames.TENANT_CONTEXT, TENANT_CONTEXT_PARAM))
                .addStatement("this.$N = $T.schema($N).confine($N)", DSL, JooqClassNames.JOOQ_TENANCY,
                    TENANT_CONTEXT_PARAM, DSL);
            attachments.assignTo(constructor);
            type.addMethod(constructor.build());
        } else if (metadata.tenantScope().emitsDiscriminatorColumn()) {

            type.addField(field(JdbcStackClassNames.TENANT_CONTEXT, TENANT_CONTEXT_PARAM))
                .addMethod(attachments.constructor(param(JooqClassNames.DSL_CONTEXT, DSL),
                    param(JdbcStackClassNames.TENANT_CONTEXT, TENANT_CONTEXT_PARAM)));
        } else {

            type.addMethod(attachments.constructor(param(JooqClassNames.DSL_CONTEXT, DSL)));
        }
        type.addMethod(erase);
        attachments.addFields(type);

        return file(metadata, type);
    }

    /**
     * Builds the eraser for an owned R2DBC entity.
     *
     * @param  metadata      the entity metadata.
     * @param  processorName the invoking processor.
     * @param  attachments   the attachments whose files go with the rows.
     * @return               the generated file.
     */
    static JavaFile r2dbc(
        final EntityMetadata metadata, final String processorName, final OwnerEraserAttachments attachments) {

        final ParameterizedTypeName result = ParameterizedTypeName
            .get(ClassName.get("java.util.concurrent", "Flow", "Publisher"), ClassName.get(Long.class));
        final MethodSpec erase
            = erase(result).addStatement("$L", R2dbcOwnerEraserParts.erasure(metadata, attachments)).build();
        final TypeSpec.Builder type = type(metadata, processorName, REACTIVE_ERASER)
            .addField(field(R2dbcClassNames.R2DBC_ENTITY_OPERATIONS, TEMPLATE))
            .addMethod(R2dbcOwnerEraserParts.constructor(metadata, attachments))
            .addMethod(entityName(metadata))
            .addMethod(OwnerEraserRelations.precedes(metadata))
            .addMethod(erase);

        if (metadata.ownership().derived()) {

            type.addField(field(R2dbcClassNames.R2DBC_PARENT_REACH, PARENT_REACH));
        }
        attachments.addFields(type);

        return file(metadata, type);
    }

    private static TypeSpec.Builder blocking(final EntityMetadata metadata, final String processorName) {

        return type(metadata, processorName, ERASER).addMethod(entityName(metadata))
            .addMethod(OwnerEraserRelations.precedes(metadata));
    }

    private static
        TypeSpec.Builder type(final EntityMetadata metadata, final String processorName, final ClassName contract) {

        return TypeSpec.classBuilder(metadata.entitySimpleName() + SUFFIX)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember("value", "$S", processorName).build())
            .addSuperinterface(contract);
    }

    private static JavaFile file(final EntityMetadata metadata, final TypeSpec.Builder type) {

        return JavaFile.builder(metadata.packageName(), type.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private static MethodSpec entityName(final EntityMetadata metadata) {

        return MethodSpec.methodBuilder("entityName")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", metadata.entitySimpleName())
            .build();
    }

    private static MethodSpec.Builder erase(final TypeName returnType) {

        return MethodSpec.methodBuilder("erase")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addParameter(param(ClassName.get(Object.class), OWNER_PARAM));
    }

    static ParameterSpec param(final TypeName type, final String name) {

        return ParameterSpec.builder(type, name).addModifiers(Modifier.FINAL).build();
    }

    private static FieldSpec field(final TypeName type, final String name) {

        return FieldSpec.builder(type, name, Modifier.PRIVATE, Modifier.FINAL).build();
    }
}

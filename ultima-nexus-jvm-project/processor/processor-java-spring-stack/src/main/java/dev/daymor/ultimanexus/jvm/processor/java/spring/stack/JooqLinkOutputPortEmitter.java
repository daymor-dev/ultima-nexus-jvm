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

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.LinkOutputPortEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.LinkReadSideBodies;
import dev.daymor.ultimanexus.jvm.processor.java.spring.LinkReadSideEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.LinkStackContext;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits a many-to-many link output port backed by jOOQ.
 *
 * <p>
 * The join table is written directly rather than through a persistence
 * context: linking inserts a row of the two ids, unlinking deletes it.
 * The read side joins the related table to the join table and delegates
 * paging to the runtime query executor, so a linked collection pages the
 * same way an unlinked one does.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile port = new JooqLinkOutputPortEmitter(tablesPackage).emit(context, outputPortClassName);
 * }
 *
 * @author Malcolm Rozé
 * @see    LinkOutputPortEmitter
 * @since  0.9.0
 */
public final class JooqLinkOutputPortEmitter implements LinkOutputPortEmitter {

    /** The injected {@code DSLContext} field name. */
    private static final String DSL_FIELD = "dsl";

    /** The constructor parameter receiving the injected context of a schema-routed port. */
    private static final String INJECTED_DSL = "injectedDsl";

    /** The injected query-executor field name. */
    private static final String EXECUTOR_FIELD = "queryExecutor";

    /** The join-entity parameter of the link write. */
    private static final String JOIN_PARAM = "joinEntity";

    /** The composite-key parameter of the link deletes and reads. */
    private static final String KEY_PARAM = "key";

    /** The id column every generated table carries. */
    private static final String ID_COLUMN = "ID";

    /** Code indent. */
    private static final String INDENT = "    ";

    /** JavaPoet param name for the framework {@code FindAllQuery} carrier. */
    private static final String QUERY_PARAM = "query";

    /** JavaPoet field assignment statement. */
    private static final String ASSIGN = "this.$N = $N";

    /** The package holding the code generator's {@code Tables} class. */
    private final String tablesPackage;

    /**
     * Creates an emitter writing against the supplied generated tables.
     *
     * @param tables the package holding the {@code Tables} class.
     */
    public JooqLinkOutputPortEmitter(final String tables) {

        this.tablesPackage = tables;
    }

    @Override
    public JavaFile emit(final LinkStackContext context, final ClassName outputPort) {

        final ClassName tables = ClassName.get(tablesPackage, "Tables");
        final ClassName targetEntity = context.relationship().targetEntityType();

        final ParameterizedTypeName portInterface = ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_LINK,
            context.metadata().entityTypeName(), targetEntity, context.joinEntity(), context.compositeKey());

        final TypeSpec.Builder builder = TypeSpec.classBuilder(outputPort.simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember("value", "$S", context.processorName())
                .build())
            .addSuperinterface(portInterface)
            .addField(
                FieldSpec.builder(JooqClassNames.DSL_CONTEXT, DSL_FIELD, Modifier.PRIVATE, Modifier.FINAL).build());

        final JooqLinkTenancy tenancy = new JooqLinkTenancy(context, tables);
        addConstructor(builder, context, tables, targetEntity, tenancy);
        addWriteSide(builder, context, tables, tenancy);

        if (tenancy.applies()) {

            builder.addMethod(tenancy.heldMethod());
        }

        if (context.hasReadSide()) {

            LinkReadSideEmitter.addOutputPortReadSide(builder, context, readSideBodies(context, tables, tenancy));
        }

        if (context.relationship().inverseReads().declared()) {

            builder.addMethod(ownerIdsLinkedTo(context, tables, tenancy));
        }
        return JavaFile.builder(context.metadata().packageName(), builder.build())
            .indent(INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    // A page of linked rows reads the target's table, so it leaves out the rows the target's soft delete hides,
    // exactly as the target's own listing does.
    private static CodeBlock targetStanding(final LinkStackContext context, final ClassName tables) {

        if (context.relationship().targetSoftDelete()) {

            return CodeBlock.of(", $T.$L.DELETED.isFalse()", tables, targetTable(context));
        }
        return CodeBlock.of("");
    }

    // Under the schema strategy a local of the field's name hides the injected context, so no statement after it
    // reads the context unguarded.
    private static String dslParameter(final JooqLinkTenancy tenancy) {

        if (tenancy.schema()) {

            return INJECTED_DSL;
        }
        return DSL_FIELD;
    }

    private static void addConstructor(
        final TypeSpec.Builder builder, final LinkStackContext context, final ClassName tables,
        final ClassName targetEntity, final JooqLinkTenancy tenancy) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(JooqClassNames.DSL_CONTEXT, dslParameter(tenancy))
                .addModifiers(Modifier.FINAL)
                .build());

        if (tenancy.schema()) {

            // The statements run on the tenant's routed connection; the context refuses to lend one while no tenant
            // is bound.
            constructor
                .addParameter(ParameterSpec.builder(JdbcStackClassNames.TENANT_CONTEXT, "tenantContext")
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addStatement("final $T $N = $T.schema(tenantContext).confine($N)", JooqClassNames.DSL_CONTEXT,
                    DSL_FIELD, JooqClassNames.JOOQ_TENANCY, INJECTED_DSL)
                .addStatement(ASSIGN, DSL_FIELD, DSL_FIELD);
        } else {

            constructor.addStatement(ASSIGN, DSL_FIELD, DSL_FIELD);
        }
        tenancy.inject(builder, constructor);

        if (context.hasReadSide()) {

            builder.addField(
                FieldSpec
                    .builder(ParameterizedTypeName.get(JooqClassNames.JOOQ_QUERY_EXECUTOR, targetEntity),
                        EXECUTOR_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                    .build());
            constructor.addStatement("this.$N = new $T<>($N, $T.$L, $T.class$L)$L", EXECUTOR_FIELD,
                JooqClassNames.JOOQ_QUERY_EXECUTOR, DSL_FIELD, tables, targetTable(context), targetEntity,
                targetStanding(context, tables), tenancy.confinedTo());

            if (context.relationship().find() && context.relationship().generatesDistinctModel()) {

                final ClassName mapper = context.relationship().targetEntityMapperType();
                final String mapperField = NamingConventions.decapitalize(mapper.simpleName());
                builder.addField(FieldSpec.builder(mapper, mapperField, Modifier.PRIVATE, Modifier.FINAL).build());
                constructor
                    .addParameter(ParameterSpec.builder(mapper, mapperField).addModifiers(Modifier.FINAL).build())
                    .addStatement(ASSIGN, mapperField, mapperField);
            }
        }
        builder.addMethod(constructor.build());
    }

    private static void addWriteSide(
        final TypeSpec.Builder builder, final LinkStackContext context, final ClassName tables,
        final JooqLinkTenancy tenancy) {

        final String join = joinTable(context);
        final String ownerColumn = ownerColumn(context);
        final String targetColumn = targetColumn(context);
        final String ownerIdGetter = "get" + context.metadata().entitySimpleName() + "Id";
        final String targetIdGetter = "get" + context.relationship().targetSourceType().simpleName() + "Id";

        builder.addMethod(MethodSpec.methodBuilder("saveLink")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(context.joinEntity())
            .addParameter(ParameterSpec.builder(context.joinEntity(), JOIN_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("final $T key = $N.getId()", context.compositeKey(), JOIN_PARAM)
            .addCode(tenancy.refuseUnheld(keyId(ownerIdGetter), keyId(targetIdGetter),
                context.metadata().entitySimpleName(), KEY_PARAM))
            .addStatement(
                "$N.insertInto($T.$L).set($T.$L.$L, key.$L()).set($T.$L.$L, key.$L())"
                    + ".onConflictDoNothing().execute()",
                DSL_FIELD, tables, join, tables, join, ownerColumn, ownerIdGetter, tables, join, targetColumn,
                targetIdGetter)
            .addStatement("return $N", JOIN_PARAM)
            .build());

        builder.addMethod(MethodSpec.methodBuilder("deleteLinkById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(context.compositeKey(), KEY_PARAM).addModifiers(Modifier.FINAL).build())
            .addCode(tenancy.skipUnheld(keyId(ownerIdGetter), keyId(targetIdGetter)))
            .addStatement("$N.deleteFrom($T.$L).where($L).execute()", DSL_FIELD, tables, join,
                linkMatch(context, tables))
            .build());

        builder.addMethod(MethodSpec.methodBuilder("existsLinkById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(boolean.class)
            .addParameter(ParameterSpec.builder(context.compositeKey(), KEY_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $L$N.fetchExists($T.$L, $L)",
                tenancy.heldPrefix(keyId(ownerIdGetter), keyId(targetIdGetter)), DSL_FIELD, tables, join,
                linkMatch(context, tables))
            .build());
    }

    private static CodeBlock keyId(final String getter) {

        return CodeBlock.of("$N.$L()", KEY_PARAM, getter);
    }

    // The inverse side's read correlates owners to a target. The owner's own surface filters one table,
    // so the owner ids are read from the join table here and the owners fetched by id there.
    private static MethodSpec ownerIdsLinkedTo(
        final LinkStackContext context, final ClassName tables, final JooqLinkTenancy tenancy) {

        final TypeName idType = context.metadata().boxedIdType();
        final String join = joinTable(context);

        return MethodSpec.methodBuilder(LinkReadSideEmitter.OWNER_IDS_LINKED_TO)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(List.class), idType))
            .addParameter(
                ParameterSpec.builder(idType, LinkReadSideEmitter.TARGET_ID).addModifiers(Modifier.FINAL).build())
            .addStatement("return $N.select($T.$L.$L).from($T.$L).where($T.$L.$L.eq($N)$L).fetch($T.$L.$L)", DSL_FIELD,
                tables, join, ownerColumn(context), tables, join, tables, join, targetColumn(context),
                LinkReadSideEmitter.TARGET_ID, tenancy.ownerHeld(join, ownerColumn(context)), tables, join,
                ownerColumn(context))
            .build();
    }

    /**
     * Returns the condition matching one link row by its composite key.
     *
     * @param  context the link surface being generated.
     * @param  tables  the generated {@code Tables} class.
     * @return         the match condition.
     */
    private static CodeBlock linkMatch(final LinkStackContext context, final ClassName tables) {

        final String join = joinTable(context);
        return CodeBlock.of("$T.$L.$L.eq($N.get$LId()).and($T.$L.$L.eq($N.get$LId()))", tables, join,
            ownerColumn(context), KEY_PARAM, context.metadata().entitySimpleName(), tables, join, targetColumn(context),
            KEY_PARAM, context.relationship().targetSourceType().simpleName());
    }

    /**
     * Returns the read-side bodies, each correlating the related table to
     * the join table through the owning row's id.
     *
     * @param  context the link surface being generated.
     * @param  tables  the generated {@code Tables} class.
     * @param  tenancy the confinement of a tenant-scoped side.
     * @return         the read-side bodies.
     */
    private static LinkReadSideBodies readSideBodies(
        final LinkStackContext context, final ClassName tables, final JooqLinkTenancy tenancy) {

        final String idParam = NamingConventions.decapitalize(context.metadata().entitySimpleName()) + "Id";
        final CodeBlock condition
            = CodeBlock.of("$T.$L.$L.in($N.select($T.$L.$L).from($T.$L).where($T.$L.$L.eq($N)$L))", tables,
                targetTable(context), ID_COLUMN, DSL_FIELD, tables, joinTable(context), targetColumn(context), tables,
                joinTable(context), tables, joinTable(context), ownerColumn(context), idParam,
                tenancy.ownerHeld(joinTable(context), ownerColumn(context)));
        return new LinkReadSideBodies(findLinkedBody(context, condition),
            CodeBlock.of("return $N.count($L)", EXECUTOR_FIELD, condition),
            CodeBlock.of("return $N.count($L) > 0", EXECUTOR_FIELD, condition));
    }

    /**
     * Returns the body reading the linked page, mapping the rows jOOQ
     * loads into the domain models the surface returns.
     *
     * <p>
     * jOOQ maps a row into the entity, so the page is mapped after the
     * fact. The query the caller supplies is model-typed and its sort
     * paths name properties both types share, so it crosses unchanged.
     * </p>
     *
     * @param  context   the link surface being generated.
     * @param  condition the condition correlating the join table.
     * @return           the {@code findLinked} body.
     */
    private static CodeBlock findLinkedBody(final LinkStackContext context, final CodeBlock condition) {

        if (!context.relationship().generatesDistinctModel()) {

            return CodeBlock.of("return $N.findAll($L, query)", EXECUTOR_FIELD, condition);
        }
        final String mapperField
            = NamingConventions.decapitalize(context.relationship().targetEntityMapperType().simpleName());
        return CodeBlock.of("return $N.findAll($L, $N.cast()).map($N::toDomain)", EXECUTOR_FIELD, condition,
            QUERY_PARAM, mapperField);
    }

    private static String joinTable(final LinkStackContext context) {

        return upper(NamingConventions.toSnakeCase(context.metadata().entitySimpleName())
            + '_'
            + NamingConventions.toSnakeCase(context.relationship().targetSourceType().simpleName()));
    }

    private static String targetTable(final LinkStackContext context) {

        return upper(NamingConventions.toSnakeCase(context.relationship().targetSourceType().simpleName()));
    }

    private static String ownerColumn(final LinkStackContext context) {

        return upper(NamingConventions.toSnakeCase(context.metadata().entitySimpleName()) + "_id");
    }

    private static String targetColumn(final LinkStackContext context) {

        return upper(NamingConventions.toSnakeCase(context.relationship().targetSourceType().simpleName()) + "_id");
    }

    private static String upper(final String name) {

        return name.toUpperCase(Locale.ROOT);
    }
}

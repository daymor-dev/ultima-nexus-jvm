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
import java.util.Map;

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
 * Emits the many-to-many link output port for a Spring Data
 * JDBC-persisted entity, writing the join table with named-parameter SQL.
 *
 * <p>
 * Spring Data JDBC deliberately models an association to another aggregate
 * as an id rather than an object graph, so a join table joining two
 * aggregate roots is not part of either aggregate and
 * {@code JdbcAggregateTemplate} never writes it. The link surface
 * therefore composes the three statements itself over
 * {@code NamedParameterJdbcOperations} — insert, delete, and exists —
 * rather than asking the aggregate template for a mapping it does not
 * have.
 * </p>
 *
 * <p>
 * The read side reuses the entity's own {@code JdbcQueryExecutor} so the
 * related page is filtered, sorted, and paginated by exactly the same code
 * path as an ordinary find: only the correlating predicate differs, and it
 * is expressed as a {@code Criteria} subquery against the join table.
 * </p>
 *
 * {@snippet :
 *
 * LinkOutputPortEmitter emitter = new JdbcLinkOutputPortEmitter();
 *
 * JavaFile port = emitter.emit(context, outputPortClassName);
 * }
 *
 * @author Malcolm Rozé
 * @see    LinkOutputPortEmitter
 * @since  0.9.0
 */
// One method per generated member of the port; the schema strategy adds the one declaring its guarded operations.
@SuppressWarnings("PMD.TooManyMethods")
public final class JdbcLinkOutputPortEmitter implements LinkOutputPortEmitter {

    /** The named-parameter operations field the statements run through. */
    private static final String JDBC_FIELD = "jdbcOperations";

    /** The query-executor field backing the read side. */
    private static final String EXECUTOR_FIELD = "queryExecutor";

    /** The join-entity parameter name. */
    private static final String JOIN_PARAM = "joinEntity";

    /** The composite-key parameter name. */
    private static final String KEY_PARAM = "key";

    /** The standard indent string for generated files. */
    private static final String INDENT = "    ";

    /** The constructor assignment statement format. */
    private static final String ASSIGN = "this.$N = $N";

    /** Annotation member {@code "value"}. */
    private static final String VALUE_MEMBER = "value";

    /** The owner-id named parameter. */
    private static final String OWNER_PARAM = "ownerId";

    /** The target-id named parameter. */
    private static final String TARGET_PARAM = "targetId";

    /** The map type the named parameters are passed in. */
    private static final ClassName MAP_TYPE = ClassName.get(Map.class);

    /** The boxed boolean the exists probe reads back. */
    private static final ClassName BOXED_BOOLEAN = ClassName.get(Boolean.class);

    /** The element type the id subquery reads back. */
    private static final ClassName OBJECT_TYPE = ClassName.get(Object.class);

    /** The constructor parameter receiving the tenant holder of a schema-routed port. */
    private static final String TENANT_CONTEXT_PARAM = "tenantContext";

    /** The constructor parameter receiving the SQL operations a schema-routed port guards. */
    private static final String SQL_PARAM = "namedJdbcOperations";

    /** The aggregate-template constructor parameter name. */
    private static final String TEMPLATE_PARAM = "aggregateTemplate";

    /** The SQL select keyword, opening a statement. */
    private static final String SELECT = "SELECT ";

    /** The SQL from keyword. */
    private static final String FROM = " FROM ";

    /** The SQL where keyword. */
    private static final String WHERE = " WHERE ";

    /** The read of one side's id off the pair's key. */
    private static final String KEY_ID = "$N.$L()";

    /** The named-parameter binding operator. */
    private static final String BIND = " = :";

    @Override
    public JavaFile emit(final LinkStackContext context, final ClassName outputPort) {

        final ClassName targetEntity = context.relationship().targetEntityType();
        final ParameterizedTypeName portInterface = ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_LINK,
            context.metadata().entityTypeName(), targetEntity, context.joinEntity(), context.compositeKey());

        final TypeSpec.Builder builder = TypeSpec.classBuilder(outputPort.simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE_MEMBER, "$S", context.processorName())
                .build())
            .addSuperinterface(portInterface)
            .addField(FieldSpec
                .builder(JdbcStackClassNames.NAMED_JDBC_OPERATIONS, JDBC_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build());

        final JdbcLinkTenancy tenancy = new JdbcLinkTenancy(context);
        addConstructor(builder, context, targetEntity, tenancy);
        addWriteSide(builder, context, tenancy);

        if (tenancy.applies()) {

            builder.addMethod(tenancy.heldMethod());
        }

        if (context.hasReadSide()) {

            LinkReadSideEmitter.addOutputPortReadSide(builder, context, readSideBodies(context, tenancy));
        }

        if (context.relationship().inverseReads().declared()) {

            builder.addMethod(ownerIdsLinkedTo(context, tenancy));
        }
        return JavaFile.builder(context.metadata().packageName(), builder.build())
            .indent(INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    // The SQL operations and the aggregate template the port reads through, and the name the constructor reads the
    // template under.
    private static String declareOperations(
        final MethodSpec.Builder constructor, final LinkStackContext context, final JdbcLinkTenancy tenancy) {

        if (tenancy.schema()) {

            // Under the schema strategy the statements run on the tenant's routed connection; they are guarded so
            // none runs with no tenant bound.
            constructor
                .addParameter(ParameterSpec.builder(JdbcStackClassNames.NAMED_JDBC_OPERATIONS, SQL_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addParameter(ParameterSpec.builder(JdbcStackClassNames.TENANT_CONTEXT, TENANT_CONTEXT_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addStatement("final $T tenancy = $T.schema($N)", JdbcStackClassNames.JDBC_TENANCY,
                    JdbcStackClassNames.JDBC_TENANCY, TENANT_CONTEXT_PARAM)
                .addStatement("this.$N = tenancy.confine($N)", JDBC_FIELD, SQL_PARAM);

            if (context.hasReadSide()) {

                constructor
                    .addParameter(ParameterSpec.builder(JdbcStackClassNames.JDBC_AGGREGATE_TEMPLATE, TEMPLATE_PARAM)
                        .addModifiers(Modifier.FINAL)
                        .build())
                    .addStatement("final $T guardedTemplate = tenancy.confine($N)",
                        JdbcStackClassNames.JDBC_AGGREGATE_OPERATIONS, TEMPLATE_PARAM);
            }
            return "guardedTemplate";
        }
        constructor.addParameter(ParameterSpec.builder(JdbcStackClassNames.NAMED_JDBC_OPERATIONS, JDBC_FIELD)
            .addModifiers(Modifier.FINAL)
            .build()).addStatement(ASSIGN, JDBC_FIELD, JDBC_FIELD);

        if (context.hasReadSide() || tenancy.applies()) {

            constructor.addParameter(ParameterSpec.builder(JdbcStackClassNames.JDBC_AGGREGATE_TEMPLATE, TEMPLATE_PARAM)
                .addModifiers(Modifier.FINAL)
                .build());
        }
        return TEMPLATE_PARAM;
    }

    private static void addConstructor(
        final TypeSpec.Builder builder, final LinkStackContext context, final ClassName targetEntity,
        final JdbcLinkTenancy tenancy) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);
        final String templateSource = declareOperations(constructor, context, tenancy);

        // The related page reads through the confined operations when either side is tenant-scoped, so they are
        // assigned before the executor that reads through them.
        if (tenancy.applies()) {

            tenancy.inject(builder, constructor, TEMPLATE_PARAM);
        }
        final String source;

        if (tenancy.applies()) {

            source = "this." + JdbcLinkTenancy.TEMPLATE_FIELD;
        } else {

            source = templateSource;
        }

        if (context.hasReadSide()) {

            builder.addField(
                FieldSpec
                    .builder(ParameterizedTypeName.get(JdbcStackClassNames.JDBC_QUERY_EXECUTOR, targetEntity),
                        EXECUTOR_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                    .build());
            constructor.addStatement(
                "this.$N = new $T<>($L, $N, () -> $L.getConverter().getMappingContext()"
                    + ".getRequiredPersistentEntity($T.class), $T.class$L)",
                EXECUTOR_FIELD, JdbcStackClassNames.JDBC_QUERY_EXECUTOR, source, JDBC_FIELD, source, targetEntity,
                targetEntity, targetStanding(context));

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

    // A page of linked rows reads the target's table, so it leaves out the rows the target's soft delete hides,
    // exactly as the target's own listing does.
    private static CodeBlock targetStanding(final LinkStackContext context) {

        if (context.relationship().targetSoftDelete()) {

            return CodeBlock.of(", $T.visible()", JdbcStackClassNames.JDBC_SOFT_DELETE);
        }
        return CodeBlock.of("");
    }

    private static void addWriteSide(
        final TypeSpec.Builder builder, final LinkStackContext context, final JdbcLinkTenancy tenancy) {

        final String join = joinTable(context);
        final String ownerColumn = ownerColumn(context);
        final String targetColumn = targetColumn(context);
        final String ownerIdGetter = "get" + context.metadata().entitySimpleName() + "Id";
        final String targetIdGetter = "get" + context.relationship().targetSourceType().simpleName() + "Id";

        // Re-linking an already-linked pair is idempotent rather than an error: the surface is a
        // PUT-style link, so a repeated call must not fail on the primary key.
        final String insert = "INSERT INTO "
            + join
            + " ("
            + ownerColumn
            + ", "
            + targetColumn
            + ") VALUES (:"
            + OWNER_PARAM
            + ", :"
            + TARGET_PARAM
            + ") ON CONFLICT DO NOTHING";

        final CodeBlock ownerId = CodeBlock.of(KEY_ID, KEY_PARAM, ownerIdGetter);
        final CodeBlock targetId = CodeBlock.of(KEY_ID, KEY_PARAM, targetIdGetter);
        builder.addMethod(MethodSpec.methodBuilder("saveLink")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(context.joinEntity())
            .addParameter(ParameterSpec.builder(context.joinEntity(), JOIN_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("final $T key = $N.getId()", context.compositeKey(), JOIN_PARAM)
            .addCode(unheldRefusal(context, tenancy, ownerId, targetId))
            .addStatement("$N.update($S, $T.of($S, key.$L(), $S, key.$L()))", JDBC_FIELD, insert, MAP_TYPE, OWNER_PARAM,
                ownerIdGetter, TARGET_PARAM, targetIdGetter)
            .addStatement("return $N", JOIN_PARAM)
            .build());

        builder.addMethod(MethodSpec.methodBuilder("deleteLinkById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(context.compositeKey(), KEY_PARAM).addModifiers(Modifier.FINAL).build())
            .addCode(unheldSkip(tenancy, ownerId, targetId))
            .addStatement("$N.update($S, $L)", JDBC_FIELD, "DELETE FROM " + join + WHERE + linkMatch(context),
                keyParameters(context))
            .build());

        builder.addMethod(MethodSpec.methodBuilder("existsLinkById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(boolean.class)
            .addParameter(ParameterSpec.builder(context.compositeKey(), KEY_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $L$T.TRUE.equals($N.queryForObject($S, $L, $T.class))",
                heldPrefix(tenancy, ownerId, targetId), BOXED_BOOLEAN, JDBC_FIELD,
                "SELECT EXISTS (SELECT 1 FROM " + join + WHERE + linkMatch(context) + ')', keyParameters(context),
                BOXED_BOOLEAN)
            .build());
    }

    // A pair joins two rows; when either is tenant-scoped, a pair naming a row of another tenant is answered as
    // one naming an absent row: never created, never removed, never reported.
    private static CodeBlock unheldRefusal(
        final LinkStackContext context, final JdbcLinkTenancy tenancy, final CodeBlock ownerId,
        final CodeBlock targetId) {

        if (!tenancy.applies()) {

            return CodeBlock.of("");
        }
        return tenancy.refuseUnheld(ownerId, targetId, context.metadata().entitySimpleName(), KEY_PARAM);
    }

    private static
        CodeBlock unheldSkip(final JdbcLinkTenancy tenancy, final CodeBlock ownerId, final CodeBlock targetId) {

        if (!tenancy.applies()) {

            return CodeBlock.of("");
        }
        return CodeBlock.builder()
            .beginControlFlow("if (!$N($L, $L))", JdbcLinkTenancy.HELD_METHOD, ownerId, targetId)
            .addStatement("return")
            .endControlFlow()
            .build();
    }

    private static
        CodeBlock heldPrefix(final JdbcLinkTenancy tenancy, final CodeBlock ownerId, final CodeBlock targetId) {

        if (!tenancy.applies()) {

            return CodeBlock.of("");
        }
        return CodeBlock.of("$N($L, $L) && ", JdbcLinkTenancy.HELD_METHOD, ownerId, targetId);
    }

    // The inverse side's read correlates owners to a target; with no join to express it in, the owner
    // ids are read from the join table and the owners fetched by id through the owner's own surface.
    private static MethodSpec ownerIdsLinkedTo(final LinkStackContext context, final JdbcLinkTenancy tenancy) {

        final TypeName idType = context.metadata().boxedIdType();
        final CodeBlock.Builder unheld = CodeBlock.builder();

        if (tenancy.targetScoped()) {

            unheld.beginControlFlow("if (!$L)", tenancy.rowHeld(LinkReadSideEmitter.TARGET_ID, false))
                .addStatement("return $T.of()", ClassName.get(List.class))
                .endControlFlow();
        }
        return MethodSpec.methodBuilder(LinkReadSideEmitter.OWNER_IDS_LINKED_TO)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(List.class), idType))
            .addParameter(
                ParameterSpec.builder(idType, LinkReadSideEmitter.TARGET_ID).addModifiers(Modifier.FINAL).build())
            .addCode(unheld.build())
            .addStatement("return $N.queryForList($S, $T.of($S, $N), $T.class)", JDBC_FIELD,
                SELECT
                    + ownerColumn(context)
                    + FROM
                    + joinTable(context)
                    + WHERE
                    + targetColumn(context)
                    + BIND
                    + TARGET_PARAM,
                MAP_TYPE, TARGET_PARAM, LinkReadSideEmitter.TARGET_ID, idType)
            .build();
    }

    private static CodeBlock keyParameters(final LinkStackContext context) {

        return CodeBlock.of("$T.of($S, $N.get$LId(), $S, $N.get$LId())", MAP_TYPE, OWNER_PARAM, KEY_PARAM,
            context.metadata().entitySimpleName(), TARGET_PARAM, KEY_PARAM,
            context.relationship().targetSourceType().simpleName());
    }

    private static String linkMatch(final LinkStackContext context) {

        return ownerColumn(context) + BIND + OWNER_PARAM + " AND " + targetColumn(context) + BIND + TARGET_PARAM;
    }

    /**
     * Returns the read-side bodies, each correlating the related table to
     * the join table through the owning row's id.
     *
     * @param  context the link surface being generated.
     * @param  tenancy the confinement of a tenant-scoped side.
     * @return         the read-side bodies.
     */
    private static LinkReadSideBodies readSideBodies(final LinkStackContext context, final JdbcLinkTenancy tenancy) {

        final String idParam = NamingConventions.decapitalize(context.metadata().entitySimpleName()) + "Id";
        final CodeBlock correlated = CodeBlock.of("$T.where($S).in($N.queryForList($S, $T.of($S, $N), $T.class))",
            JdbcStackClassNames.CRITERIA, "id", JDBC_FIELD,
            SELECT
                + targetColumn(context)
                + FROM
                + joinTable(context)
                + WHERE
                + ownerColumn(context)
                + BIND
                + OWNER_PARAM,
            MAP_TYPE, OWNER_PARAM, idParam, OBJECT_TYPE);
        final CodeBlock criteria;

        // The pairs of an owner of another tenant are read as those of an absent owner: none.
        if (tenancy.ownerScoped()) {

            criteria = CodeBlock.of("($L ? $L : $T.where($S).isNull())", tenancy.rowHeld(idParam, true), correlated,
                JdbcStackClassNames.CRITERIA, "id");
        } else {

            criteria = correlated;
        }

        return new LinkReadSideBodies(findLinkedBody(context, criteria),
            CodeBlock.of("return $N.countMatching($L)", EXECUTOR_FIELD, criteria),
            CodeBlock.of("return $N.countMatching($L) > 0", EXECUTOR_FIELD, criteria));
    }

    /**
     * Returns the body reading the linked page, mapping the rows the
     * executor loads into the domain models the surface returns.
     *
     * @param  context  the link surface being generated.
     * @param  criteria the criteria correlating the join table.
     * @return          the {@code findLinked} body.
     */
    private static CodeBlock findLinkedBody(final LinkStackContext context, final CodeBlock criteria) {

        if (!context.relationship().generatesDistinctModel()) {

            return CodeBlock.of("return $N.findAllMatching($L, query)", EXECUTOR_FIELD, criteria);
        }
        final String mapperField
            = NamingConventions.decapitalize(context.relationship().targetEntityMapperType().simpleName());
        return CodeBlock.of("return $N.findAllMatching($L, query.cast()).map($N::toDomain)", EXECUTOR_FIELD, criteria,
            mapperField);
    }

    private static String joinTable(final LinkStackContext context) {

        return NamingConventions.toSnakeCase(context.metadata().entitySimpleName())
            + '_'
            + NamingConventions.toSnakeCase(context.relationship().targetSourceType().simpleName());
    }

    private static String ownerColumn(final LinkStackContext context) {

        return NamingConventions.toSnakeCase(context.metadata().entitySimpleName()) + "_id";
    }

    private static String targetColumn(final LinkStackContext context) {

        return NamingConventions.toSnakeCase(context.relationship().targetSourceType().simpleName()) + "_id";
    }
}

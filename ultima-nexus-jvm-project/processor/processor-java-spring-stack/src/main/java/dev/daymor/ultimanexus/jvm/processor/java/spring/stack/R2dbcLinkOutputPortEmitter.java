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
import java.util.concurrent.Flow;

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
import dev.daymor.ultimanexus.jvm.processor.java.spring.LinkReadSideEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.LinkStackContext;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the many-to-many link output port for an R2DBC-persisted entity,
 * writing the join table with named-parameter SQL over the reactive
 * {@code DatabaseClient}.
 *
 * <p>
 * Spring Data R2DBC maps no association of any kind, so a join table
 * joining two aggregate roots is not part of either entity and nothing in
 * the store writes it. The link surface therefore composes the three
 * statements itself — insert, delete and exists — exactly as the blocking
 * Spring Data JDBC peer does, but returning publishers so the request
 * thread is never held while the database answers.
 * </p>
 *
 * <p>
 * The insert is an upsert ({@code ON CONFLICT DO NOTHING}), which is what
 * makes linking idempotent: a repeated {@code PUT} on the same pair
 * succeeds instead of failing on the join table's primary key, and two
 * concurrent requests cannot race between a read and a write.
 * </p>
 *
 * {@snippet :
 *
 * LinkOutputPortEmitter emitter = new R2dbcLinkOutputPortEmitter();
 *
 * JavaFile port = emitter.emit(context, outputPortClassName);
 * }
 *
 * @author Malcolm Rozé
 * @see    LinkOutputPortEmitter
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
public final class R2dbcLinkOutputPortEmitter implements LinkOutputPortEmitter {

    /** The entity template the statements run through. */
    static final String TEMPLATE_FIELD = "template";

    /** The count backing a linked page's reported total. */
    private static final String COUNT_LINKED = "countAllLinked";

    /** The query-executor field backing the read side. */
    private static final String EXECUTOR_FIELD = "queryExecutor";

    /** The page-query parameter name. */
    private static final String QUERY_PARAM = "query";

    /** The join-entity parameter name. */
    private static final String JOIN_PARAM = "joinEntity";

    /** The composite-key parameter name. */
    private static final String KEY_PARAM = "key";

    /** The standard indent string for generated files. */
    private static final String INDENT = "    ";

    /** Returns a publisher as a flow. */
    private static final String RETURN_FLOW = "return $T.$N($L)";

    /** The composite key's local in the write bodies. */
    private static final String KEY_PREFIX = "key.";

    /** Annotation member {@code "value"}. */
    private static final String VALUE_MEMBER = "value";

    /** The owner-id named parameter. */
    private static final String OWNER_PARAM = "ownerId";

    /** The target-id named parameter. */
    private static final String TARGET_PARAM = "targetId";

    /** The SQL select keyword, opening a statement. */
    private static final String SELECT = "SELECT ";

    /** The SQL from keyword. */
    private static final String FROM = " FROM ";

    /** The SQL where keyword. */
    private static final String WHERE = " WHERE ";

    /** The shared prefix of the two by-key statements, which bind the same two parameters. */
    private static final String BY_KEY_STATEMENT
        = "$N.getDatabaseClient().sql($S)\n    .bind($S, $N.$L())\n    .bind($S, $N.$L())";

    /** The named-parameter binding operator. */
    private static final String BIND = " = :";

    /** The reactive publisher-to-Flow bridge method. */
    private static final String TO_FLOW = "toFlow";

    @Override
    public JavaFile emit(final LinkStackContext context, final ClassName outputPort) {

        final ClassName targetEntity = context.relationship().targetEntityType();
        final R2dbcLinkTargetAccess ownership = new R2dbcLinkTargetAccess(context);
        final ParameterizedTypeName portInterface = ParameterizedTypeName.get(ownership.portInterface(),
            context.metadata().entityTypeName(), targetEntity, context.joinEntity(), context.compositeKey());

        final R2dbcLinkTenancy tenancy = new R2dbcLinkTenancy(context);
        final TypeSpec.Builder builder = TypeSpec.classBuilder(outputPort.simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE_MEMBER, "$S", context.processorName())
                .build())
            .addSuperinterface(portInterface)
            .addField(FieldSpec
                .builder(R2dbcClassNames.R2DBC_ENTITY_OPERATIONS, TEMPLATE_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build());

        addConstructor(builder, context, ownership, tenancy);
        tenancy.addRequireMethod(builder, TEMPLATE_FIELD);
        addWriteSide(builder, context, tenancy);
        ownership.addTargetInScope(builder);

        if (context.hasReadSide()) {

            addReadSide(builder, context, targetEntity, ownership, tenancy);
        }

        if (context.relationship().inverseReads().declared()) {

            builder.addMethod(ownerIdsLinkedTo(context, ownership, tenancy));
        }

        return JavaFile.builder(context.metadata().packageName(), builder.build())
            .indent(INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    private static void addConstructor(
        final TypeSpec.Builder builder, final LinkStackContext context, final R2dbcLinkTargetAccess ownership,
        final R2dbcLinkTenancy tenancy) {

        final MethodSpec.Builder constructor
            = MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(ParameterSpec
                    .builder(R2dbcClassNames.R2DBC_ENTITY_TEMPLATE, tenancy.templateParameter(TEMPLATE_FIELD))
                    .addModifiers(Modifier.FINAL)
                    .build());
        tenancy.assignTemplate(constructor, TEMPLATE_FIELD);

        if (context.hasReadSide()) {

            final ClassName targetEntity = context.relationship().targetEntityType();
            builder.addField(
                FieldSpec
                    .builder(ParameterizedTypeName.get(R2dbcClassNames.R2DBC_QUERY_EXECUTOR, targetEntity),
                        EXECUTOR_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                    .build());
            constructor.addStatement("this.$N = new $T<>($N, $T.class$L)", EXECUTOR_FIELD,
                R2dbcClassNames.R2DBC_QUERY_EXECUTOR, TEMPLATE_FIELD, targetEntity, targetStanding(context));
        }
        ownership.inject(builder, constructor);
        builder.addMethod(constructor.build());
    }

    // A page of linked rows reads the target's table, so it leaves out the rows the target's soft delete hides,
    // exactly as the target's own listing does.
    private static CodeBlock targetStanding(final LinkStackContext context) {

        if (context.relationship().targetSoftDelete()) {

            return CodeBlock.of(", $T.visible()", R2dbcClassNames.R2DBC_SOFT_DELETE);
        }
        return CodeBlock.of("");
    }

    /**
     * Adds the read side, correlating the related table to the join table
     * through the owning row's id.
     *
     * <p>
     * The correlation is a subquery expressed as a {@code Criteria}, so the
     * related page is filtered, sorted and paginated by exactly the same
     * code path as an ordinary find — only the predicate differs. It is
     * resolved to the set of ids first because Spring Data's relational
     * {@code Criteria} has no subquery form, and R2DBC cannot join.
     * </p>
     *
     * @param builder      the output-port class builder.
     * @param context      the link surface being generated.
     * @param targetEntity the related entity type.
     * @param ownership    narrows the linked rows when the target is owned.
     * @param tenancy      confines the read to the pairs of the request's tenant.
     */
    private static void addReadSide(
        final TypeSpec.Builder builder, final LinkStackContext context, final ClassName targetEntity,
        final R2dbcLinkTargetAccess ownership, final R2dbcLinkTenancy tenancy) {

        final String ownerField = NamingConventions.decapitalize(context.metadata().entitySimpleName());
        final String idParam = ownerField + "Id";
        final String cap = NamingConventions.capitalize(ownerField);
        final TypeName idType = context.metadata().boxedIdType();
        final String selectIds = SELECT
            + targetColumn(context)
            + FROM
            + joinTable(context)
            + WHERE
            + ownerColumn(context)
            + BIND
            + OWNER_PARAM;

        final CodeBlock linkedIds = idsFromJoinTable(selectIds, OWNER_PARAM, idParam, idType);

        final CodeBlock linkedRows
            = ownership.narrowed(CodeBlock.of("$T.where($S).in(ids)", R2dbcClassNames.CRITERIA, "id"));

        if (context.relationship().find()) {

            final MethodSpec.Builder findLinked
                = MethodSpec.methodBuilder("findLinked").addModifiers(Modifier.PUBLIC).returns(flowOf(targetEntity));
            ownership.addScopeParameter(findLinked);
            builder.addMethod(
                findLinked.addParameter(ParameterSpec.builder(idType, idParam).addModifiers(Modifier.FINAL).build())
                    .addParameter(ParameterSpec
                        .builder(ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, targetEntity), QUERY_PARAM)
                        .addModifiers(Modifier.FINAL)
                        .build())
                    .addStatement(RETURN_FLOW, ReactorClassNames.REACTOR_FLOW, TO_FLOW,
                        tenancy.guardedFlux(CodeBlock.of(
                            "$L\n    .flatMapMany(ids -> ids.isEmpty()\n        ? $T.empty()"
                                + "\n        : $N.findAllMatching($L, $N))",
                            linkedIds, ReactorClassNames.FLUX, EXECUTOR_FIELD, linkedRows, QUERY_PARAM), idParam, null))
                    .build());

            // The total a page reports is the size of the whole linked set, not of the slice returned,
            // so it needs its own count — emitted whenever FIND is declared rather than only when
            // COUNT is, because the page envelope always carries the number and a wrong one stops
            // every pager at the first page.
            builder.addMethod(cardinality(COUNT_LINKED, ClassName.get(Long.class), idType, idParam,
                tenancy.guardedMono(emptySafeCount(linkedIds, linkedRows), idParam, null), ownership));
        }

        if (context.relationship().count()) {

            builder.addMethod(cardinality("countBy" + cap + "Id", ClassName.get(Long.class), idType, idParam,
                tenancy.guardedMono(emptySafeCount(linkedIds, linkedRows), idParam, null), ownership));
        }

        if (context.relationship().exists()) {

            builder.addMethod(cardinality("existsBy" + cap + "Id", ClassName.get(Boolean.class), idType, idParam,
                tenancy.guardedMono(existsBody(linkedIds, linkedRows, ownership), idParam, null), ownership));
        }
    }

    // Without ownership any linked id is a visible link. With it, the linked rows must also be in scope,
    // so the answer is a count of those rather than of the join table.
    private static CodeBlock existsBody(
        final CodeBlock linkedIds, final CodeBlock linkedRows, final R2dbcLinkTargetAccess ownership) {

        if (!ownership.applies()) {

            return CodeBlock.of("$L\n    .map(ids -> !ids.isEmpty())", linkedIds);
        }
        return CodeBlock.of(
            "$L\n    .flatMap(ids -> ids.isEmpty()\n        ? $T.just(false)"
                + "\n        : $N.countMatching($L).map(linked -> linked > 0))",
            linkedIds, ReactorClassNames.MONO, EXECUTOR_FIELD, linkedRows);
    }

    // The inverse side's read correlates owners to a target. R2DBC cannot join, so the owner ids are read
    // from the join table here and the owners fetched by id through the owner's own service, which is what
    // keeps that read narrowed and shaped exactly like the owner's own list.
    private static MethodSpec ownerIdsLinkedTo(
        final LinkStackContext context, final R2dbcLinkTargetAccess ownership, final R2dbcLinkTenancy tenancy) {

        final TypeName idType = context.metadata().boxedIdType();
        final String select = SELECT
            + ownerColumn(context)
            + FROM
            + joinTable(context)
            + WHERE
            + targetColumn(context)
            + BIND
            + TARGET_PARAM;

        final CodeBlock ownerIds = idsFromJoinTable(select, TARGET_PARAM, LinkReadSideEmitter.TARGET_ID, idType);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(LinkReadSideEmitter.OWNER_IDS_LINKED_TO)
            .addModifiers(Modifier.PUBLIC)
            .returns(flowOf(ParameterizedTypeName.get(ClassName.get(List.class), idType)));
        ownership.addScopeParameter(method);
        method.addParameter(
            ParameterSpec.builder(idType, LinkReadSideEmitter.TARGET_ID).addModifiers(Modifier.FINAL).build());

        final CodeBlock tenantOwnerIds = tenantOwnerIds(context, ownerIds, tenancy);

        if (!ownership.applies()) {

            return method
                .addStatement(RETURN_FLOW, ReactorClassNames.REACTOR_FLOW, TO_FLOW,
                    tenancy.guardedMono(tenantOwnerIds, null, LinkReadSideEmitter.TARGET_ID))
                .build();
        }
        // A target outside the caller's scope has no owners to them: the empty list answers the empty page,
        // which is what an unknown target gives, so a probe learns nothing about somebody else's row.
        return method
            .addStatement(RETURN_FLOW, ReactorClassNames.REACTOR_FLOW, TO_FLOW,
                tenancy.guardedMono(
                    CodeBlock.of("$L\n    .flatMap(inScope -> inScope\n        ? $L\n        : $T.just($T.of()))",
                        ownership.targetInScope(CodeBlock.of("$N", LinkReadSideEmitter.TARGET_ID)), tenantOwnerIds,
                        ReactorClassNames.MONO, ClassName.get(List.class)),
                    null, LinkReadSideEmitter.TARGET_ID))
            .build();
    }

    // The owners a target is linked to, kept to the ones the request's tenant holds: the join table names every
    // tenant's owners, so the ids it returns are read back through the confined template before they are handed on.
    private static CodeBlock tenantOwnerIds(
        final LinkStackContext context, final CodeBlock ownerIds, final R2dbcLinkTenancy tenancy) {

        if (!tenancy.ownerScoped()) {

            return ownerIds;
        }
        final ClassName ownerEntity = context.metadata().entityTypeName();

        return CodeBlock.of(
            "$L\n    .flatMap(ids -> ids.isEmpty()\n        ? $T.just(ids)\n        : $N.select($T.class)"
                + "\n            .matching($T.query($T.where($S).in(ids)).columns($S))\n            .all()"
                + "\n            .map(owner -> owner.getId())\n            .collectList())",
            ownerIds, ReactorClassNames.MONO, TEMPLATE_FIELD, ownerEntity, R2dbcClassNames.QUERY,
            R2dbcClassNames.CRITERIA, "id", "id");
    }

    // The ids the join table pairs with one side, read as a list: R2DBC cannot join, so the other side's
    // rows are then fetched by these ids.
    private static CodeBlock idsFromJoinTable(
        final String select, final String bindName, final String idParam, final TypeName idType) {

        return CodeBlock
            .of("$N.getDatabaseClient().sql($S)\n    .bind($S, $N)\n    .map((row, meta) -> row.get(0, $T.class))"
                + "\n    .all()\n    .collectList()", TEMPLATE_FIELD, select, bindName, idParam, idType);
    }

    // An empty id list would render as "IN ()", which Postgres rejects outright — a freshly created
    // record with no links is the common case, not an edge one.
    private static CodeBlock emptySafeCount(final CodeBlock linkedIds, final CodeBlock linkedRows) {

        return CodeBlock.of(
            "$L\n    .flatMap(ids -> ids.isEmpty()\n        ? $T.just(0L)" + "\n        : $N.countMatching($L))",
            linkedIds, ReactorClassNames.MONO, EXECUTOR_FIELD, linkedRows);
    }

    private static MethodSpec cardinality(
        final String name, final ClassName element, final TypeName idType, final String idParam, final CodeBlock body,
        final R2dbcLinkTargetAccess ownership) {

        final MethodSpec.Builder method
            = MethodSpec.methodBuilder(name).addModifiers(Modifier.PUBLIC).returns(flowOf(element));
        ownership.addScopeParameter(method);
        return method.addParameter(ParameterSpec.builder(idType, idParam).addModifiers(Modifier.FINAL).build())
            .addStatement(RETURN_FLOW, ReactorClassNames.REACTOR_FLOW, TO_FLOW, body)
            .build();
    }

    private static void addWriteSide(
        final TypeSpec.Builder builder, final LinkStackContext context, final R2dbcLinkTenancy tenancy) {

        final String join = joinTable(context);
        final String ownerColumn = ownerColumn(context);
        final String targetColumn = targetColumn(context);
        final String ownerIdGetter = "get" + context.metadata().entitySimpleName() + "Id";
        final String targetIdGetter = "get" + context.relationship().targetSourceType().simpleName() + "Id";

        // Re-linking an already-linked pair is idempotent rather than an error: the surface is a
        // PUT-style link, so a repeated call must not fail on the primary key. Doing it in the
        // statement rather than as a read-then-write also removes the race between two requests.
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

        builder.addMethod(MethodSpec.methodBuilder("saveLink")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(flowOf(context.joinEntity()))
            .addParameter(ParameterSpec.builder(context.joinEntity(), JOIN_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("final $T key = $N.getId()", context.compositeKey(), JOIN_PARAM)
            .addStatement(RETURN_FLOW, ReactorClassNames.REACTOR_FLOW, TO_FLOW,
                tenancy.guardedMono(
                    CodeBlock.of(
                        "$N.getDatabaseClient().sql($S)\n    .bind($S, key.$L())\n    .bind($S, key.$L())"
                            + "\n    .fetch().rowsUpdated()\n    .thenReturn($N)",
                        TEMPLATE_FIELD, insert, OWNER_PARAM, ownerIdGetter, TARGET_PARAM, targetIdGetter, JOIN_PARAM),
                    KEY_PREFIX + ownerIdGetter + "()", KEY_PREFIX + targetIdGetter + "()"))
            .build());

        builder.addMethod(MethodSpec.methodBuilder("deleteLinkById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(flowOf(ClassName.get(Void.class)))
            .addParameter(ParameterSpec.builder(context.compositeKey(), KEY_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(RETURN_FLOW, ReactorClassNames.REACTOR_FLOW, TO_FLOW,
                tenancy.guardedMono(
                    CodeBlock.of(BY_KEY_STATEMENT + "\n    .fetch().rowsUpdated()\n    .then()", TEMPLATE_FIELD,
                        "DELETE FROM " + join + WHERE + linkMatch(context), OWNER_PARAM, KEY_PARAM, ownerIdGetter,
                        TARGET_PARAM, KEY_PARAM, targetIdGetter),
                    KEY_PREFIX + ownerIdGetter + "()", KEY_PREFIX + targetIdGetter + "()"))
            .build());

        builder.addMethod(MethodSpec.methodBuilder("existsLinkById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(flowOf(ClassName.get(Boolean.class)))
            .addParameter(ParameterSpec.builder(context.compositeKey(), KEY_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(RETURN_FLOW, ReactorClassNames.REACTOR_FLOW, TO_FLOW, tenancy.guardedMono(
                CodeBlock.of(
                    BY_KEY_STATEMENT
                        + "\n    .map((row, meta) -> row.get(0, $T.class))\n    .one()\n    .defaultIfEmpty($T.FALSE)",
                    TEMPLATE_FIELD, "SELECT EXISTS (SELECT 1 FROM " + join + WHERE + linkMatch(context) + ')',
                    OWNER_PARAM, KEY_PARAM, ownerIdGetter, TARGET_PARAM, KEY_PARAM, targetIdGetter,
                    ClassName.get(Boolean.class), ClassName.get(Boolean.class)),
                KEY_PREFIX + ownerIdGetter + "()", KEY_PREFIX + targetIdGetter + "()"))
            .build());
    }

    private static TypeName flowOf(final TypeName element) {

        return ParameterizedTypeName.get(ClassName.get(Flow.Publisher.class), element);
    }

    private static String linkMatch(final LinkStackContext context) {

        return ownerColumn(context) + BIND + OWNER_PARAM + " AND " + targetColumn(context) + BIND + TARGET_PARAM;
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

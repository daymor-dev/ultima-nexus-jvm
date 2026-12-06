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

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the write of the collection relationships a generated Spring Data JDBC adapter stores outside the aggregate: a
 * many-to-many's join table.
 *
 * <p>
 * Spring Data JDBC keeps a many-to-many in a join table that belongs to neither aggregate, so saving or replacing an
 * owner never writes it. The adapter does, after the row is stored and in the same transaction: the collection the
 * model carries is the owner's whole desired membership, a {@code null} one means "not supplied" and leaves the links
 * alone, an empty one clears them. Every member must name a row the caller may reach, looked up through the adapter's
 * (tenant-confined) aggregate operations: another tenant's row is answered as a missing one and nothing is written.
 * A {@code patchable} one-to-many is refused for this store by {@link PatchableCollectionPrecondition}: its
 * children are part of the owner's aggregate.
 * </p>
 *
 * {@snippet :
 *
 * JdbcCollectionLinks links = new JdbcCollectionLinks(metadata, domainType);
 *
 * if (links.applies()) {
 *
 *     links.addMembers(builder, constructor, "jdbcOperations");
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalCollectionLinks
 * @since  0.9.0
 */
final class JdbcCollectionLinks {

    /** The method writing every collection of a stored owner. */
    static final String WRITE_METHOD = "writeCollections";

    /** The field holding the runtime that rewrites the tables. */
    private static final String ROWS_FIELD = "relationRows";

    /** The adapter's aggregate-operations field. */
    private static final String TEMPLATE_FIELD = "template";

    /** The owner-id parameter of the write method. */
    private static final String ID_PARAM = "id";

    /** The model parameter of the write method. */
    private static final String MODEL_PARAM = "model";

    /** The invocation of the write method. */
    private static final String INVOKE = "$N($L, $N)";

    /** The statement building a table description. */
    private static final String NEW_LINKS = "new $T($S, $S, $S)";

    /** The collections the adapter writes. */
    private final List<RelationalCollectionLinks.Link> links;

    /** The domain model the adapter speaks. */
    private final ClassName domainType;

    /** The owner's id type. */
    private final TypeName idType;

    /**
     * Creates the emission for one entity.
     *
     * @param metadata the entity metadata.
     * @param domain   the domain model type the port speaks.
     */
    JdbcCollectionLinks(final EntityMetadata metadata, final ClassName domain) {

        this.links = RelationalCollectionLinks.of(metadata)
            .stream()
            .filter(link -> link.kind() == RelationalCollectionLinks.Kind.JOIN_TABLE)
            .toList();
        this.domainType = domain;
        this.idType = metadata.boxedIdType();
    }

    /**
     * Whether the adapter writes any collection.
     *
     * @return {@code true} when the entity has a many-to-many.
     */
    boolean applies() {

        return !links.isEmpty();
    }

    /**
     * Whether any member of a collection belongs to a tenant, so the adapter must reach rows through confined
     * operations.
     *
     * @return {@code true} when a member is tenant-scoped.
     */
    boolean reachesTenantScopedRows() {

        return links.stream().anyMatch(RelationalCollectionLinks.Link::tenantScoped);
    }

    /**
     * Declares the table descriptions and the runtime writing them.
     *
     * @param adapter     the adapter under construction.
     * @param constructor its constructor.
     * @param jdbcParam   the constructor parameter holding the named-parameter operations.
     */
    void addMembers(final TypeSpec.Builder adapter, final MethodSpec.Builder constructor, final String jdbcParam) {

        if (!applies()) {

            return;
        }
        adapter.addField(
            FieldSpec.builder(JdbcStackClassNames.JDBC_RELATION_ROWS, ROWS_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build());
        constructor.addStatement("this.$N = new $T($N)", ROWS_FIELD, JdbcStackClassNames.JDBC_RELATION_ROWS, jdbcParam);

        for (final RelationalCollectionLinks.Link link: links) {

            adapter.addField(FieldSpec
                .builder(JdbcStackClassNames.RELATIONAL_LINKS, link.constantName(), Modifier.PRIVATE, Modifier.STATIC,
                    Modifier.FINAL)
                .initializer(NEW_LINKS, JdbcStackClassNames.RELATIONAL_LINKS, link.table(), link.ownerColumn(),
                    link.targetColumn())
                .build());
        }
    }

    /**
     * The statement running the write of every collection the model carries.
     *
     * @param  idExpression the expression of the stored owner's id.
     * @return              the statement, empty when the entity has no such collection.
     */
    CodeBlock call(final String idExpression) {

        if (!applies()) {

            return CodeBlock.of("");
        }
        return CodeBlock.builder().addStatement(INVOKE, WRITE_METHOD, idExpression, MODEL_PARAM).build();
    }

    /**
     * The invocation, as an expression, writing every collection the model carries.
     *
     * @param  idExpression the expression of the stored owner's id.
     * @return              the call expression.
     */
    CodeBlock callInline(final String idExpression) {

        return CodeBlock.of(INVOKE, WRITE_METHOD, idExpression, MODEL_PARAM);
    }

    /**
     * The method writing every collection the model carries.
     *
     * @return the method.
     */
    MethodSpec method() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(WRITE_METHOD)
            .addModifiers(Modifier.PRIVATE)
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(domainType, MODEL_PARAM).addModifiers(Modifier.FINAL).build());

        for (final RelationalCollectionLinks.Link link: links) {

            appendWrite(method, link);
        }
        return method.build();
    }

    // The members are looked up one by one through the confined operations before anything is written, so a member
    // the caller cannot reach is refused as a client error of the body, as on every other store, and leaves the
    // owner's links as they were.
    private static void appendWrite(final MethodSpec.Builder method, final RelationalCollectionLinks.Link link) {

        final ParameterizedTypeName members = ParameterizedTypeName.get(ClassName.get(Collection.class),
            WildcardTypeName.subtypeOf(link.elementType()));
        final String local = link.property().fieldName();
        method.beginControlFlow("if ($N.$L() != null)", MODEL_PARAM, link.accessor())
            .addStatement("final $T $N = $N.$L()", members, local, MODEL_PARAM, link.accessor())
            .addStatement("final $T<$T> $NIds = new $T<>($N.size())", List.class, Object.class, local, ArrayList.class,
                local)
            .beginControlFlow("for (final $T related: $N)", link.elementType(), local)
            .beginControlFlow("if (!$N.existsById(related.$L(), $T.class))", TEMPLATE_FIELD, link.idAccessor(),
                link.targetEntity())
            .addStatement("throw new $T($S + related.$L() + $S)", SpringClassNames.INVALID_INPUT_EXCEPTION,
                link.targetName() + " ", link.idAccessor(), " does not exist")
            .endControlFlow()
            .addStatement("$NIds.add(related.$L())", local, link.idAccessor())
            .endControlFlow()
            .addStatement("$N.replaceLinks($N, $N, $NIds)", ROWS_FIELD, link.constantName(), ID_PARAM, local)
            .endControlFlow();
    }
}

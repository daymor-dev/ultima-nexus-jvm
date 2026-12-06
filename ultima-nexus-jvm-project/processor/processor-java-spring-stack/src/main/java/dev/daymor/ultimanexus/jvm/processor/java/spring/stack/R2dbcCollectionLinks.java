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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the write of the collection relationships a generated reactive R2DBC adapter stores itself: a many-to-many's
 * join table and a {@code patchable} one-to-many stored by the child's foreign key.
 *
 * <p>
 * Spring Data R2DBC maps no association, so nothing in the store writes either. The adapter does, as one more step of
 * the write's own reactive chain, after the row is stored: the collection the entity carries is the owner's whole
 * desired membership, a {@code null} one means "not supplied" and leaves the stored one alone, an empty one clears it.
 * Every member must name an existing row, looked up before anything is written, so a member that is absent is refused
 * as a missing row and the owner's membership is left as it was. The reactive stack states no tenant in its
 * statements, so no member is confined by one.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcCollectionLinks links = new R2dbcCollectionLinks(metadata);
 *
 * CodeBlock written = links.after(CodeBlock.of("template.update(row)"), "id", "model");
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalCollectionLinks
 * @since  0.9.0
 */
final class R2dbcCollectionLinks {

    /** The method writing every collection of a stored owner. */
    private static final String WRITE_METHOD = "writeCollections";

    /** The field holding the runtime that rewrites the tables. */
    private static final String ROWS_FIELD = "relationRows";

    /** The adapter's template field. */
    private static final String TEMPLATE_FIELD = "template";

    /** The owner-id parameter of the write method. */
    private static final String ID_PARAM = "id";

    /** The model parameter of the write method. */
    private static final String MODEL_PARAM = "model";

    /** The statement checking every member exists, then rewriting the stored membership. */
    private static final String MEMBERS_EXIST = "written = written.thenMany($T.fromIterable($NIds)"
        + ".concatMap(memberId -> $N.exists($T.query($T.where($S).is(memberId)), $T.class)"
        + ".filter($T::booleanValue)"
        + ".switchIfEmpty($T.error(() -> new $T($S + memberId + $S)))))"
        + ".then($T.defer(() -> $L))";

    /** The statement building a table description. */
    private static final String NEW_LINKS = "new $T($S, $S, $S)";

    /** The collections the adapter writes. */
    private final List<RelationalCollectionLinks.Link> links;

    /** The owner's id type. */
    private final TypeName idType;

    /** The stored entity, which is the model the adapter speaks. */
    private final ClassName entityType;

    /**
     * Creates the emission for one entity.
     *
     * @param metadata the entity metadata.
     */
    R2dbcCollectionLinks(final EntityMetadata metadata) {

        this.links = RelationalCollectionLinks.of(metadata, true);
        this.idType = metadata.boxedIdType();
        this.entityType = metadata.entityTypeName();
    }

    /**
     * Whether the adapter writes any collection.
     *
     * @return {@code true} when the entity has a many-to-many or a patchable one-to-many.
     */
    boolean applies() {

        return !links.isEmpty();
    }

    /**
     * Declares the table descriptions and the runtime writing them.
     *
     * @param adapter     the adapter under construction.
     * @param constructor its constructor.
     */
    void addMembers(final TypeSpec.Builder adapter, final MethodSpec.Builder constructor) {

        if (!applies()) {

            return;
        }
        adapter.addField(
            FieldSpec.builder(R2dbcClassNames.R2DBC_RELATION_ROWS, ROWS_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build());
        constructor.addStatement("this.$N = new $T($N.getDatabaseClient())", ROWS_FIELD,
            R2dbcClassNames.R2DBC_RELATION_ROWS, TEMPLATE_FIELD);

        for (final RelationalCollectionLinks.Link link: links) {

            if (link.kind() == RelationalCollectionLinks.Kind.JOIN_TABLE) {

                adapter.addField(FieldSpec
                    .builder(R2dbcClassNames.RELATIONAL_LINKS, link.constantName(), Modifier.PRIVATE, Modifier.STATIC,
                        Modifier.FINAL)
                    .initializer(NEW_LINKS, R2dbcClassNames.RELATIONAL_LINKS, link.table(), link.ownerColumn(),
                        link.targetColumn())
                    .build());
            } else {

                adapter.addField(FieldSpec
                    .builder(R2dbcClassNames.CHILD_LINKS, link.constantName(), Modifier.PRIVATE, Modifier.STATIC,
                        Modifier.FINAL)
                    .initializer(NEW_LINKS, R2dbcClassNames.CHILD_LINKS, link.table(), link.targetColumn(),
                        link.ownerColumn())
                    .build());
            }
        }
    }

    /**
     * Continues a write that completes with the stored entity by writing the collections the model carries, so the
     * write completes with the entity once the collections are stored, and empty when the write stored nothing.
     *
     * @param  write        the expression of the write, a {@code Mono} of the stored entity.
     * @param  idExpression the expression of the stored owner's id.
     * @param  model        the local holding the entity the collections are read from.
     * @return              the continued expression, the write itself when the entity has no such collection.
     */
    CodeBlock after(final CodeBlock write, final String idExpression, final String model) {

        if (!applies()) {

            return write;
        }
        return CodeBlock.of("$L.flatMap(stored -> $N($L, $N).thenReturn(stored))", write, WRITE_METHOD, idExpression,
            model);
    }

    /**
     * Adds the method writing every collection the model carries, when the entity has any.
     *
     * @param adapter the adapter under construction.
     */
    void addMethodTo(final TypeSpec.Builder adapter) {

        if (applies()) {

            adapter.addMethod(method());
        }
    }

    private MethodSpec method() {

        final ClassName mono = ReactorClassNames.MONO;
        final MethodSpec.Builder method = MethodSpec.methodBuilder(WRITE_METHOD)
            .addModifiers(Modifier.PRIVATE)
            .returns(ParameterizedTypeName.get(mono, ClassName.get(Void.class)))
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(entityType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("$T<$T> written = $T.empty()", mono, Void.class, mono);

        for (final RelationalCollectionLinks.Link link: links) {

            appendWrite(method, link);
        }
        return method.addStatement("return written").build();
    }

    // Every member is looked up first, so one that is absent errors the chain before the membership is touched.
    private static void appendWrite(final MethodSpec.Builder method, final RelationalCollectionLinks.Link link) {

        final String local = link.property().fieldName();
        final CodeBlock rewrite;

        if (link.kind() == RelationalCollectionLinks.Kind.JOIN_TABLE) {

            rewrite = CodeBlock.of("$N.replaceLinks($N, $N, $NIds)", ROWS_FIELD, link.constantName(), ID_PARAM, local);
        } else {

            rewrite
                = CodeBlock.of("$N.replaceChildren($N, $N, $NIds)", ROWS_FIELD, link.constantName(), ID_PARAM, local);
        }
        method.beginControlFlow("if ($N.$L() != null)", MODEL_PARAM, link.accessor())
            .addStatement("final $T<$T> $NIds = $N.$L().stream().<$T>map($T::$L).toList()", List.class, Object.class,
                local, MODEL_PARAM, link.accessor(), Object.class, link.elementType(), link.idAccessor())
            .addStatement(MEMBERS_EXIST, ReactorClassNames.FLUX, local, TEMPLATE_FIELD, R2dbcClassNames.QUERY,
                R2dbcClassNames.CRITERIA, ID_PARAM, link.targetEntity(), Boolean.class, ReactorClassNames.MONO,
                SpringClassNames.INVALID_INPUT_EXCEPTION, link.targetName() + " ", " does not exist",
                ReactorClassNames.MONO, rewrite)
            .endControlFlow();
    }
}

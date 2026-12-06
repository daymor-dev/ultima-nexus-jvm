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

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.r2dbc.R2dbcReferenceKeys;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;

/**
 * Emits how a generated reactive adapter attaches the to-one references of the
 * rows it reads.
 *
 * <p>
 * Spring Data R2DBC maps no association, so a row comes back holding its
 * foreign keys and none of the rows they point at. The adapter loads them per
 * <em>page</em> rather than per row: every key a page holds is collected and
 * each referenced table is read once with {@code WHERE id IN (…)}, so a page of
 * any size costs one statement per reference instead of two per row. A single
 * lookup goes through the same loader with a page of one.
 * </p>
 *
 * {@snippet :
 * R2dbcReferenceLoaders references = new R2dbcReferenceLoaders(metadata, "template");
 *
 * references.addTo(adapter);
 * // template.selectOne(...) + references.ofOne()
 * // queryExecutor.findAll(filter, query) + references.ofPage()
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcOutputAdapterGenerator
 * @see    R2dbcReferenceKeys
 * @since  0.9.0
 */
final class R2dbcReferenceLoaders {

    /** The generated method attaching every reference to a batch of rows. */
    private static final String WITH_REFERENCES = "withReferences";

    /** The rows parameter the generated loaders take. */
    private static final String ROWS = "rows";

    /** The {@code id} column every referenced table is keyed by. */
    private static final String ID_COLUMN = "id";

    /** The entity whose adapter is being generated. */
    private final EntityMetadata metadata;

    /** The adapter's {@code R2dbcEntityTemplate} field name. */
    private final String templateField;

    /**
     * Creates the emitter for one entity's adapter.
     *
     * @param entityMetadata the entity.
     * @param template       the adapter's template field name.
     */
    R2dbcReferenceLoaders(final EntityMetadata entityMetadata, final String template) {

        this.metadata = entityMetadata;
        this.templateField = template;
    }

    /**
     * Returns the operators attaching every reference to the single row a
     * lookup produced, or an empty block when the entity holds none.
     *
     * @return the chain to append.
     */
    CodeBlock ofOne() {

        if (references().isEmpty()) {

            return CodeBlock.of("");
        }
        return CodeBlock.of("\n    .flatMap(row -> $N($T.of(row)))\n    .map($T::getFirst)", WITH_REFERENCES,
            ClassName.get(List.class), ClassName.get(List.class));
    }

    /**
     * Returns the operators attaching every reference to the rows of a page,
     * or an empty block when the entity holds none.
     *
     * <p>
     * The page is collected so its references load together, then re-emitted
     * in the order the query gave it.
     * </p>
     *
     * @return the chain to append.
     */
    CodeBlock ofPage() {

        if (references().isEmpty()) {

            return CodeBlock.of("");
        }
        return CodeBlock.of("\n    .collectList()\n    .flatMap(this::$N)\n    .flatMapIterable($N -> $N)",
            WITH_REFERENCES, ROWS, ROWS);
    }

    /**
     * Adds the batch loader and one loader per reference to the adapter, or
     * nothing when the entity holds no reference.
     *
     * @param adapter the adapter under construction.
     */
    void addTo(final TypeSpec.Builder adapter) {

        final List<PropertyDescriptor> references = references();

        if (references.isEmpty()) {

            return;
        }
        adapter.addMethod(withReferences(references));

        for (final PropertyDescriptor reference: references) {

            adapter.addMethod(loader(reference));
        }
    }

    // Every map is loaded before any row is rebuilt: a rebuilt row derives each key from its reference,
    // so rebuilding once per reference would drop the keys of those not attached yet.
    private MethodSpec withReferences(final List<PropertyDescriptor> references) {

        final ParameterizedTypeName rowsType = rowsType();
        final CodeBlock.Builder rebuilt = CodeBlock.builder().add("row.toBuilder()");

        for (final PropertyDescriptor reference: references) {

            rebuilt.add(".$N($N.get(row.$N()))", reference.fieldName(), loadedName(reference),
                R2dbcReferenceKeys.keyName(reference));
        }
        rebuilt.add(".build()");
        final PropertyDescriptor last = references.getLast();
        CodeBlock body = CodeBlock.of("$N($N).map($N -> $N.stream().map(row -> $L).toList())", loaderName(last), ROWS,
            loadedName(last), ROWS, rebuilt.build());

        for (final PropertyDescriptor reference: references.reversed().subList(1, references.size())) {

            body = CodeBlock.of("$N($N).flatMap($N -> $L)", loaderName(reference), ROWS, loadedName(reference), body);
        }

        return MethodSpec.methodBuilder(WITH_REFERENCES)
            .addModifiers(Modifier.PRIVATE)
            .returns(ParameterizedTypeName.get(ReactorClassNames.MONO, rowsType))
            .addParameter(ParameterSpec.builder(rowsType, ROWS).addModifiers(Modifier.FINAL).build())
            .addStatement("return $L", body)
            .build();
    }

    // An empty key set answers without a query: IN () is a syntax error on PostgreSQL, and a page whose
    // rows reference nothing is ordinary.
    private MethodSpec loader(final PropertyDescriptor reference) {

        final ClassName target = reference.relationship().targetEntityType();
        final TypeName keyType = metadata.boxedIdType();
        final TypeName loadedType = ParameterizedTypeName.get(ClassName.get(Map.class), keyType, target);

        return MethodSpec.methodBuilder(loaderName(reference))
            .addModifiers(Modifier.PRIVATE)
            .returns(ParameterizedTypeName.get(ReactorClassNames.MONO, loadedType))
            .addParameter(ParameterSpec.builder(rowsType(), ROWS).addModifiers(Modifier.FINAL).build())
            .addStatement("final $T keys = $N.stream().map($T::$N).filter($T::nonNull).collect($T.toSet())",
                ParameterizedTypeName.get(ClassName.get(Set.class), keyType), ROWS, metadata.entityTypeName(),
                R2dbcReferenceKeys.keyName(reference), ClassName.get(Objects.class), ClassName.get(Collectors.class))
            .beginControlFlow("if (keys.isEmpty())")
            .addStatement("return $T.just($T.emptyMap())", ReactorClassNames.MONO, ClassName.get(Collections.class))
            .endControlFlow()
            .addStatement(
                "return $N.select($T.class).matching($T.query($T.where($S).in(keys)$L)).all()"
                    + ".collectMap($T::getId)",
                templateField, target, R2dbcClassNames.QUERY, R2dbcClassNames.CRITERIA, ID_COLUMN,
                visibleTarget(reference), target)
            .build();
    }

    // A row pointing at a soft-deleted target keeps its key but gets no target: the loaded map has no entry for
    // it, so the reference reads as absent, exactly as the blocking stack answers it, rather than exposing the
    // data of a row the owner of the target has deleted.
    private static CodeBlock visibleTarget(final PropertyDescriptor reference) {

        if (!reference.relationship().targetSoftDelete()) {

            return CodeBlock.of("");
        }
        return CodeBlock.of(".and($T.visible())", R2dbcClassNames.R2DBC_SOFT_DELETE);
    }

    private ParameterizedTypeName rowsType() {

        return ParameterizedTypeName.get(ClassName.get(List.class), metadata.entityTypeName());
    }

    private List<PropertyDescriptor> references() {

        return R2dbcReferenceKeys.references(metadata);
    }

    private static String loaderName(final PropertyDescriptor reference) {

        final String field = reference.fieldName();

        return "load" + Character.toUpperCase(field.charAt(0)) + field.substring(1);
    }

    private static String loadedName(final PropertyDescriptor reference) {

        return reference.fieldName() + "ById";
    }
}

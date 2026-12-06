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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;

/**
 * Emits the lookup by business key of the generated reactive R2DBC adapter.
 *
 * <p>
 * The lookup is the by-id read with the key as its predicate: the key's equality criteria are joined to the owner scope
 * the caller passes, to the visibility of a soft-deleting entity, and the row's references are attached as the by-id
 * read attaches them. A row outside the scope completes empty, exactly as an absent key does, so the answer does not
 * disclose that the key is real.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcBusinessKeyEmitter lookup = new R2dbcBusinessKeyEmitter(metadata, ownership, trash, references, "template");
 *
 * MethodSpec method = lookup.method(entityType);
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcOutputAdapterGenerator
 * @see    R2dbcByIdBodies
 * @since  0.9.0
 */
final class R2dbcBusinessKeyEmitter {

    /** The lookup's parameter. */
    private static final String KEY_PARAM = "businessKey";

    /** The conjunct joined to the key's criteria. */
    private static final String AND = ".and($L)";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** Emits the row-ownership narrowing every read applies. */
    private final R2dbcOwnershipEmitter ownership;

    /** Emits the visibility restriction of a soft-deleting entity. */
    private final R2dbcSoftDeleteEmitter trash;

    /** Emits how the references of the row read are attached. */
    private final R2dbcReferenceLoaders references;

    /** The adapter's {@code R2dbcEntityTemplate} field name. */
    private final String templateField;

    /**
     * Creates the emission for one entity.
     *
     * @param entityMetadata   the entity metadata.
     * @param ownershipEmitter the entity's row-ownership emitter.
     * @param softDelete       the entity's soft-delete emitter.
     * @param referenceLoaders the entity's reference loaders.
     * @param template         the adapter's template field name.
     */
    R2dbcBusinessKeyEmitter(
        final EntityMetadata entityMetadata, final R2dbcOwnershipEmitter ownershipEmitter,
        final R2dbcSoftDeleteEmitter softDelete, final R2dbcReferenceLoaders referenceLoaders, final String template) {

        this.metadata = entityMetadata;
        this.ownership = ownershipEmitter;
        this.trash = softDelete;
        this.references = referenceLoaders;
        this.templateField = template;
    }

    /**
     * The port the lookup fulfils: the scope-taking one for an owned entity.
     *
     * @param  entityType the stored entity type.
     * @return            the parameterized output port, or none when the entity declares no business key.
     */
    List<TypeName> ports(final ClassName entityType) {

        if (!metadata.hasBusinessKey()) {

            return List.of();
        }
        return List.of(ParameterizedTypeName.get(
            ownership.either(R2dbcClassNames.REACTIVE_OUTPUT_PORT_FIND_BY_BUSINESS_KEY_OWNED,
                R2dbcClassNames.REACTIVE_OUTPUT_PORT_FIND_BY_BUSINESS_KEY),
            metadata.businessKey().keyType(), entityType));
    }

    /**
     * The lookup by business key.
     *
     * @param  entityType the stored entity type.
     * @return            the methods: the lookup, or none when the entity declares no business key.
     */
    List<MethodSpec> methods(final ClassName entityType) {

        if (!metadata.hasBusinessKey()) {

            return List.of();
        }
        final BusinessKeyField key = metadata.businessKey();
        final MethodSpec.Builder method = MethodSpec.methodBuilder("findByBusinessKey")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(Flow.Publisher.class), entityType));

        if (ownership.applies()) {

            method.addParameter(ownership.scopeParameter());
        }
        method.addParameter(ParameterSpec.builder(key.keyType(), KEY_PARAM).addModifiers(Modifier.FINAL).build());
        final CodeBlock selected = CodeBlock.of("$N.selectOne($T.query($L), $T.class)$L", templateField,
            R2dbcClassNames.QUERY, criteria(key), entityType, references.ofOne());
        method.addStatement("return $T.toFlow($L)", ReactorClassNames.REACTOR_FLOW,
            ownership.reach(null, selected, false));
        return List.of(method.build());
    }

    // The scope and the visibility are conjuncts of the whole key criteria, so nothing in the key can escape them.
    private CodeBlock criteria(final BusinessKeyField key) {

        final CodeBlock.Builder criteria
            = CodeBlock.builder().add("$T.criteria($N", R2dbcClassNames.RELATIONAL_BUSINESS_KEY, KEY_PARAM);

        for (final BusinessKeyField.Component component: key.components()) {

            criteria.add(", $S", component.fieldName());
        }
        criteria.add(")");

        if (ownership.applies()) {

            criteria.add(AND, ownership.scopedCriteria());
        }

        if (trash.applies()) {

            criteria.add(AND, trash.visible());
        }
        return criteria.build();
    }
}

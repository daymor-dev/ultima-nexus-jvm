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
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.BusinessKeyClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the lookup by business key of the generated Spring Data JDBC adapter.
 *
 * <p>
 * The lookup is the by-id read with a different predicate: the key's equality criteria are joined to the owner
 * restriction of an owned entity and to the visibility of a soft-deleting one, and are read through the adapter's own
 * template, which confines a tenant-scoped table to the current tenant. A row the caller may not read is therefore
 * reported exactly as an absent key is, and a tenant-scoped key is unique within its tenant, never across them.
 * </p>
 *
 * {@snippet :
 *
 * JdbcBusinessKeyEmitter lookup = new JdbcBusinessKeyEmitter(metadata, ownership, trash);
 *
 * if (lookup.applies()) {
 *
 *     lookup.addMethod(builder, domainType, "entityMapper");
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcOutputAdapterGenerator
 * @since  0.9.0
 */
final class JdbcBusinessKeyEmitter {

    /** The adapter's field holding the runtime lookup. */
    static final String FIELD_NAME = "businessKeyLookup";

    /** The lookup's parameter. */
    private static final String KEY_PARAM = "businessKey";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** Narrows an owned entity's reads to the caller's rows. */
    private final JdbcOwnershipEmitter ownership;

    /** Confines a soft-deleting entity's reads to its visible rows. */
    private final JdbcSoftDeleteEmitter trash;

    /**
     * Creates the emission for one entity.
     *
     * @param entityMetadata   the entity metadata.
     * @param ownershipEmitter the entity's ownership narrowing.
     * @param softDelete       the entity's soft-delete emitter.
     */
    JdbcBusinessKeyEmitter(
        final EntityMetadata entityMetadata, final JdbcOwnershipEmitter ownershipEmitter,
        final JdbcSoftDeleteEmitter softDelete) {

        this.metadata = entityMetadata;
        this.ownership = ownershipEmitter;
        this.trash = softDelete;
    }

    /**
     * Whether the entity declares a business key, and so is looked up by it.
     *
     * @return {@code true} when the lookup is emitted.
     */
    boolean applies() {

        return metadata.hasBusinessKey();
    }

    /**
     * The port the lookup fulfils.
     *
     * @param  domainType the domain type the port speaks.
     * @return            the parameterized output port, or none when the entity declares no business key.
     */
    List<TypeName> ports(final ClassName domainType) {

        if (!applies()) {

            return List.of();
        }
        return List.of(ParameterizedTypeName.get(BusinessKeyClassNames.OUTPUT_PORT_FIND_BY_BUSINESS_KEY,
            metadata.businessKey().keyType(), domainType));
    }

    /**
     * Declares the runtime lookup on the adapter, when the entity declares a business key.
     *
     * @param adapter    the adapter type being built.
     * @param entityType the stored entity type.
     */
    void addField(final TypeSpec.Builder adapter, final ClassName entityType) {

        if (!applies()) {

            return;
        }
        adapter.addField(
            FieldSpec
                .builder(ParameterizedTypeName.get(JdbcStackClassNames.JDBC_BUSINESS_KEY_LOOKUP, entityType),
                    FIELD_NAME, Modifier.PRIVATE, Modifier.FINAL)
                .build());
    }

    /**
     * Builds the runtime lookup over the adapter's (tenant-confined) template, when the entity declares a business
     * key.
     *
     * @param constructor   the adapter's constructor.
     * @param templateField the adapter's template field.
     * @param entityType    the stored entity type.
     */
    void addInitializer(final MethodSpec.Builder constructor, final String templateField, final ClassName entityType) {

        if (!applies()) {

            return;
        }
        final CodeBlock standing;

        if (trash.applies()) {

            standing = CodeBlock.of("$T.visible()", JdbcStackClassNames.JDBC_SOFT_DELETE);
        } else {

            standing = CodeBlock.of("$T.empty()", JdbcStackClassNames.CRITERIA);
        }
        constructor.addStatement("this.$N = new $T<>($N, $T.class, $L$L)", FIELD_NAME,
            JdbcStackClassNames.JDBC_BUSINESS_KEY_LOOKUP, templateField, entityType, standing, properties());
    }

    /**
     * Adds the lookup by business key, when the entity declares one.
     *
     * @param adapter     the adapter type being built.
     * @param domainType  the domain type the port speaks.
     * @param mapperField the adapter's entity-mapper field, or {@code null} when the entity is the domain model.
     */
    void addMethod(final TypeSpec.Builder adapter, final ClassName domainType, final @Nullable String mapperField) {

        if (applies()) {

            adapter.addMethod(method(domainType, mapperField));
        }
    }

    private MethodSpec method(final ClassName domainType, final @Nullable String mapperField) {

        final BusinessKeyField key = metadata.businessKey();
        final CodeBlock find;

        if (ownership.applies()) {

            find = CodeBlock.of("$N.find($N, $L)", FIELD_NAME, KEY_PARAM, ownership.restriction());
        } else {

            find = CodeBlock.of("$N.find($N)", FIELD_NAME, KEY_PARAM);
        }
        final MethodSpec.Builder builder = MethodSpec.methodBuilder("findByBusinessKey")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, domainType))
            .addParameter(ParameterSpec.builder(key.keyType(), KEY_PARAM).addModifiers(Modifier.FINAL).build());

        if (mapperField == null) {

            return builder.addStatement("return $L", find).build();
        }
        return builder.addStatement("return $L.map($N::toDomain)", find, mapperField).build();
    }

    // The key's properties, as the trailing arguments the runtime lookup translates the key through.
    private CodeBlock properties() {

        final CodeBlock.Builder properties = CodeBlock.builder();

        for (final BusinessKeyField.Component component: metadata.businessKey().components()) {

            properties.add(", $S", component.fieldName());
        }
        return properties.build();
    }
}

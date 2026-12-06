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
import com.squareup.javapoet.MethodSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;

/**
 * The parts of a generated R2DBC owner eraser that differ for an entity owned
 * through a parent: how it erases, and what its constructor builds.
 *
 * <p>
 * An entity with an owner of its own erases by comparing an owner column. One
 * owned through a parent has none, so its rows go with the parents the owner owns,
 * which the eraser reaches through the same narrowing its adapter reads with.
 * </p>
 *
 * {@snippet :
 *
 * CodeBlock erasure = R2dbcOwnerEraserParts.erasure(metadata);
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnerEraserGenerator
 * @since  0.9.0
 */
final class R2dbcOwnerEraserParts {

    /** The package of the R2DBC runtime helpers. */
    private static final String R2DBC_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.r2dbc";

    /** The R2DBC erasure helper. */
    private static final ClassName R2DBC_ERASURE = ClassName.get(R2DBC_PACKAGE, "R2dbcOwnerErasure");

    /** The R2DBC erasure helper removing the files hanging off the owned rows. */
    private static final ClassName R2DBC_FILE_ERASURE = ClassName.get(R2DBC_PACKAGE, "R2dbcFileErasure");

    private R2dbcOwnerEraserParts() {

        // Not instantiable
    }

    /**
     * Returns the erasing statement.
     *
     * <p>
     * An entity with attachments reads the ids of the owner's rows first, has every attachment service remove
     * the files hanging off them, erases the rows, and only then schedules the unused objects for deletion
     * after the commit.
     * </p>
     *
     * @param  metadata    the entity metadata.
     * @param  attachments the attachments whose files go with the rows.
     * @return             the statement, returning the flow of erased rows.
     */
    static CodeBlock erasure(final EntityMetadata metadata, final OwnerEraserAttachments attachments) {

        if (attachments.isEmpty()) {

            return CodeBlock.of("return $T.toFlow($L)", ReactorClassNames.REACTOR_FLOW, erasureMono(metadata));
        }
        return CodeBlock.of("return $T.toFlow($T.erase($N, $L, $L, $L))", ReactorClassNames.REACTOR_FLOW,
            R2DBC_FILE_ERASURE, OwnerEraserAttachments.STORAGE_FIELD, idsMono(metadata), attachments.detachers(),
            erasureMono(metadata));
    }

    private static CodeBlock erasureMono(final EntityMetadata metadata) {

        if (metadata.ownership().derived()) {

            return CodeBlock.of("$T.eraseThroughParent($N, $T.class, $N, $N)", R2DBC_ERASURE,
                OwnerEraserGenerator.TEMPLATE, metadata.entityTypeName(), OwnerEraserGenerator.PARENT_REACH,
                OwnerEraserGenerator.OWNER_PARAM);
        }

        return CodeBlock.of("$T.erase($N, $T.class, $S, $N, $L)", R2DBC_ERASURE, OwnerEraserGenerator.TEMPLATE,
            metadata.entityTypeName(), metadata.ownerColumn(), OwnerEraserGenerator.OWNER_PARAM,
            OwnerEraserRelations.dependents(metadata));
    }

    private static CodeBlock idsMono(final EntityMetadata metadata) {

        if (metadata.ownership().derived()) {

            return CodeBlock.of("$T.ownedIdsThroughParent($N, $T.class, $T.class, $N, $N)", R2DBC_ERASURE,
                OwnerEraserGenerator.TEMPLATE, metadata.entityTypeName(), metadata.boxedIdType(),
                OwnerEraserGenerator.PARENT_REACH, OwnerEraserGenerator.OWNER_PARAM);
        }

        return CodeBlock.of("$T.ownedIds($N, $T.class, $T.class, $S, $N)", R2DBC_ERASURE, OwnerEraserGenerator.TEMPLATE,
            metadata.entityTypeName(), metadata.boxedIdType(), metadata.ownerColumn(),
            OwnerEraserGenerator.OWNER_PARAM);
    }

    /**
     * Returns the eraser's constructor.
     *
     * @param  metadata    the entity metadata.
     * @param  attachments the attachments whose files go with the rows.
     * @return             the constructor.
     */
    static MethodSpec constructor(final EntityMetadata metadata, final OwnerEraserAttachments attachments) {

        // An owner's rows of a tenant-scoped entity are erased within the pipeline's tenant only: the eraser holds
        // the confined template, so neither its statements nor its dependents' can reach another tenant.
        final R2dbcTenantScope tenancy = new R2dbcTenantScope(metadata);
        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(
                OwnerEraserGenerator.param(R2dbcClassNames.R2DBC_ENTITY_TEMPLATE, OwnerEraserGenerator.TEMPLATE));
        tenancy.addContextParameter(constructor);
        constructor.addStatement("this.$N = $L", OwnerEraserGenerator.TEMPLATE,
            tenancy.confined(OwnerEraserGenerator.TEMPLATE));

        if (!metadata.ownership().derived()) {

            attachments.assignTo(constructor);
            return constructor.build();
        }
        final PropertyDescriptor reference = metadata.ownerParentReference().orElseThrow();
        final TargetAccess parent = reference.relationship().targetAccess();

        constructor.addParameter(OwnerEraserGenerator.param(R2dbcClassNames.R2DBC_OWNERSHIP_RESOLVER, "ownership"))
            .addStatement("this.$N = new $T(this.$N, ownership, $S, $T.class, $S, $S, $S)",
                OwnerEraserGenerator.PARENT_REACH, R2dbcClassNames.R2DBC_PARENT_REACH, OwnerEraserGenerator.TEMPLATE,
                parent.entityName(), reference.relationship().targetEntityType(), metadata.ownerParentColumn(),
                parent.ownerColumn(), parent.publishedColumn());
        attachments.assignTo(constructor);

        return constructor.build();
    }
}

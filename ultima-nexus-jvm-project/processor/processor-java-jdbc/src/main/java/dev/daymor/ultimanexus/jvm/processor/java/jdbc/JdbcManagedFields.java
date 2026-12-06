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

package dev.daymor.ultimanexus.jvm.processor.java.jdbc;

import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalSoftDeleteField;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalTenantColumn;

/**
 * The columns a generated Spring Data JDBC entity maps for the framework rather than for the model: the
 * soft-delete flag and the tenant discriminator.
 *
 * <p>
 * Both are insert-only and stay out of the builder, the constructors and the equality, so the model never sees
 * them; the store adapter alone changes the flag, and nothing changes the tenant after the insert wrote it.
 * </p>
 *
 * {@snippet :
 *
 * JdbcManagedFields.addFields(entity, metadata);
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcEntityClassGenerator
 * @since  0.9.0
 */
final class JdbcManagedFields {

    private JdbcManagedFields() {

        // Not instantiable
    }

    /**
     * Declares the managed fields the entity needs.
     *
     * @param entity   the entity type being built.
     * @param metadata the entity metadata.
     */
    static void addFields(final TypeSpec.Builder entity, final EntityMetadata metadata) {

        if (metadata.softDelete()) {

            entity
                .addField(RelationalSoftDeleteField.field(JdbcClassNames.INSERT_ONLY_PROPERTY, JdbcClassNames.COLUMN));
        }

        if (metadata.tenantScope().emitsDiscriminatorColumn()) {

            entity.addField(RelationalTenantColumn.field(JdbcClassNames.JDBC_TENANT_COLUMN,
                JdbcClassNames.INSERT_ONLY_PROPERTY, JdbcClassNames.COLUMN));
        }
    }

    /**
     * Declares the package-private accessors of the managed fields the store adapter reads.
     *
     * @param entity   the entity type being built.
     * @param metadata the entity metadata.
     */
    static void addAccessors(final TypeSpec.Builder entity, final EntityMetadata metadata) {

        if (metadata.softDelete()) {

            entity.addMethod(RelationalSoftDeleteField.accessor());
        }
    }
}

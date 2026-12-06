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

package dev.daymor.ultimanexus.jvm.processor.java.r2dbc;

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalSoftDeleteField;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalTenantColumn;
import dev.daymor.ultimanexus.jvm.processor.common.migration.SpecialColumn;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension;

/**
 * Contributes the columns a reactive R2DBC entity's table needs beyond the ones its properties map.
 *
 * <p>
 * A soft-deleting R2DBC entity maps a {@code deleted} flag column (see {@link RelationalSoftDeleteField}), so its
 * migration has to create it. The JPA backend gets that column from Hibernate's soft-delete support; the R2DBC one
 * cannot, because it maps no Hibernate entity, and the reactive application does not necessarily carry the Hibernate
 * processor at all. Without this contribution the migration would create a table the generated entity cannot be
 * inserted into.
 * </p>
 *
 * <p>
 * A row-level {@code @TenantScoped} entity maps the tenant discriminator column too (see
 * {@link RelationalTenantColumn}), which the adapter writes on insert and compares in every statement.
 * </p>
 *
 * <p>
 * The soft-delete column is {@code NOT NULL}, so adding it to a table that already holds rows needs a value for them:
 * the
 * existing rows are live, hence {@code false}.
 * </p>
 *
 * {@snippet :
 *
 * List<SpecialColumn> columns = new R2dbcEntityGenerationExtension().specialColumns(metadata);
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalSoftDeleteField
 * @since  0.9.0
 */
public final class R2dbcEntityGenerationExtension implements EntityGenerationExtension {

    @Override
    public List<SpecialColumn> specialColumns(final EntityMetadata metadata) {

        if (!metadata.adapterPlan().hasR2dbcOutput()) {

            return List.of();
        }
        final List<SpecialColumn> columns = new ArrayList<>(2);

        if (metadata.softDelete()) {

            columns.add(RelationalSoftDeleteField.column());
        }

        // The adapter confines a row-level tenant-scoped entity by this column, so the migration must create it.
        if (metadata.tenantScope().emitsDiscriminatorColumn()) {

            columns.add(RelationalTenantColumn.column());
        }
        return List.copyOf(columns);
    }
}

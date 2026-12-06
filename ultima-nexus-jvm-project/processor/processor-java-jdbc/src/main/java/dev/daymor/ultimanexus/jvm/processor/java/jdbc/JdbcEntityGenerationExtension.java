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

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalSoftDeleteField;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalTenantColumn;
import dev.daymor.ultimanexus.jvm.processor.common.migration.SpecialColumn;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension;

/**
 * Contributes the column a soft-deleting Spring Data JDBC entity's table needs beyond the ones its properties map.
 *
 * <p>
 * Spring Data JDBC has no soft delete of its own, so the framework keeps a {@code deleted} flag column
 * (see {@link RelationalSoftDeleteField}) that the generated adapter hides, restores and lists rows through. The
 * Hibernate backend contributes that column only for a JPA entity, and the application does not necessarily carry
 * the Hibernate processor at all, so without this contribution the migration would create a table the adapter's
 * statements cannot run against.
 * </p>
 *
 * {@snippet :
 *
 * List<SpecialColumn> columns = new JdbcEntityGenerationExtension().specialColumns(metadata);
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalSoftDeleteField
 * @since  0.9.0
 */
public final class JdbcEntityGenerationExtension implements EntityGenerationExtension {

    @Override
    public List<SpecialColumn> specialColumns(final EntityMetadata metadata) {

        if (!metadata.adapterPlan().hasJdbcOutput()) {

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

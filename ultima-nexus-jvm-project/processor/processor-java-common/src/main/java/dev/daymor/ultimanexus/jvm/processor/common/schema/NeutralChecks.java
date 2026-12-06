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

package dev.daymor.ultimanexus.jvm.processor.common.schema;

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves an entity's {@code @Check} declarations into the backend-neutral
 * check constraints the generated migrations create.
 *
 * <p>
 * The JPA entity has long carried them as {@code @CheckConstraint}, but the
 * generated migrations are the schema an application actually runs — Hibernate
 * validates it rather than creating it, and never compares check constraints —
 * so a check read only where the entity was emitted existed nowhere. The
 * table-level checks come first, then each field's in declaration order, so
 * the rendered script is stable from one build to the next.
 * </p>
 *
 * {@snippet :
 *
 * List<PersistenceConfig.CheckDefinition> checks = NeutralChecks.resolve(source, environment, extensions);
 * }
 *
 * @author Malcolm Rozé
 * @see    NeutralTableShape
 * @since  0.9.0
 */
public final class NeutralChecks {

    private NeutralChecks() {

        // Not instantiable
    }

    /**
     * Returns the entity's check constraints.
     *
     * @param  type        the annotated source type.
     * @param  environment the source environment.
     * @param  extensions  the persistence extensions, which decide the business key the schema resolver reads.
     * @return             the checks, table-level first, then per field in declaration order.
     */
    public static List<PersistenceConfig.CheckDefinition> resolve(
        final SourceType type, final SourceEnvironment environment, final EntityGenerationExtensions extensions) {

        final SchemaConfig schema
            = SchemaConfigResolver.resolve(type, environment, BusinessKeyConfigResolver.resolve(type, extensions));
        final List<PersistenceConfig.CheckDefinition> resolved = new ArrayList<>(schema.tableChecks().size());

        schema.tableChecks().forEach(check -> resolved.add(definitionOf(check)));

        for (final SourceProperty property: type.properties()) {

            schema.checksForColumn(property.simpleName()).forEach(check -> resolved.add(definitionOf(check)));
        }
        return List.copyOf(resolved);
    }

    private static PersistenceConfig.CheckDefinition definitionOf(final SchemaConfig.CheckConstraintDefinition check) {

        return new PersistenceConfig.CheckDefinition(check.name(), check.expression());
    }
}

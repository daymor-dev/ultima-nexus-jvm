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

package dev.daymor.ultimanexus.jvm.processor.common.schemadoc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

/**
 * Renders one or more {@link SchemaModel} instances into
 * <a href="https://dbml.dbdiagram.io/docs/">DBML</a> (Database Markup
 * Language) for dbdocs.io and dbdiagram.io.
 *
 * <p>
 * Each entity becomes a DBML {@code Table} with its columns and column
 * settings ({@code pk}, {@code not null}). Relationships are emitted as
 * standalone {@code Ref} lines using the short-form operators
 * ({@code >} many-to-one, {@code -} one-to-one, {@code <>}
 * many-to-many) and reference the foreign-key column on the owning
 * side. A {@code Ref} is only emitted when both endpoints are present
 * in the rendered set, so the output stays self-consistent.
 * </p>
 *
 * {@snippet :
 *
 * String dbml = new DbmlRenderer().render(List.of(companyModel));
 * // Table companies {
 * // id uuid [pk]
 * // name varchar [not null]
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class DbmlRenderer {

    /** Two-space indent for columns inside a table block. */
    private static final String INDENT = "  ";

    /** Line separator used in the rendered output. */
    private static final String NL = "\n";

    /**
     * Renders the given models into a single DBML document.
     *
     * @param  models the entity models to render (rendered in the
     *                given order)
     * @return        the DBML document text
     */
    public String render(final List<SchemaModel> models) {

        final Map<String,
            SchemaModel> byEntity = models.stream()
                .collect(Collectors.toMap(SchemaModel::entityName, model -> model, (first, second) -> first,
                    LinkedHashMap::new));
        final StringBuilder out = new StringBuilder(256);

        for (final SchemaModel model: models) {

            appendTable(out, model);
        }
        appendRefs(out, models, byEntity);
        return out.toString();
    }

    private static void appendTable(final StringBuilder out, final SchemaModel model) {

        out.append("Table ").append(model.tableName()).append(" {").append(NL);

        for (final SchemaModel.Column column: model.columns()) {

            appendColumn(out, column);
        }
        out.append('}').append(NL).append(NL);
    }

    private static void appendColumn(final StringBuilder out, final SchemaModel.Column column) {

        out.append(INDENT).append(column.name()).append(' ').append(column.sqlType());
        final List<String> settings = columnSettings(column);

        if (!settings.isEmpty()) {

            out.append(" [").append(String.join(", ", settings)).append(']');
        }
        out.append(NL);
    }

    private static List<String> columnSettings(final SchemaModel.Column column) {

        final List<String> settings = new ArrayList<>(2);

        if (column.primaryKey()) {

            settings.add("pk");
        }

        if (!column.nullable() && !column.primaryKey()) {

            settings.add("not null");
        }
        return settings;
    }

    private static void appendRefs(
        final StringBuilder out, final List<SchemaModel> models, final Map<String, SchemaModel> byEntity) {

        final Set<String> known = byEntity.keySet();

        for (final SchemaModel model: models) {

            for (final SchemaModel.Relationship relationship: model.relationships()) {

                appendRef(out, model, relationship, byEntity, known);
            }
        }
    }

    private static void appendRef(
        final StringBuilder out, final SchemaModel model, final SchemaModel.Relationship relationship,
        final Map<String, SchemaModel> byEntity, final Set<String> known) {

        if (!known.contains(relationship.targetEntity())) {

            return;
        }
        final SchemaModel target = byEntity.get(relationship.targetEntity());
        final String operator = operator(relationship.cardinality());

        if (operator == null) {

            return;
        }
        out.append("Ref: ")
            .append(model.tableName())
            .append('.')
            .append(sourceColumn(model, relationship))
            .append(' ')
            .append(operator)
            .append(' ')
            .append(target.tableName())
            .append('.')
            .append(primaryKeyColumn(target))
            .append(NL);
    }

    // A many-to-many is stored in a join table, so the owning table holds no column for it; DBML draws
    // that relationship between the two primary keys.
    private static String sourceColumn(final SchemaModel model, final SchemaModel.Relationship relationship) {

        if (relationship.column().isEmpty()) {

            return primaryKeyColumn(model);
        }
        return relationship.column();
    }

    private static String primaryKeyColumn(final SchemaModel target) {

        return target.columns()
            .stream()
            .filter(SchemaModel.Column::primaryKey)
            .map(SchemaModel.Column::name)
            .findFirst()
            .orElse("id");
    }

    private static @Nullable String operator(final SchemaModel.Cardinality cardinality) {

        return switch (cardinality) {

            case MANY_TO_ONE -> ">";
            case ONE_TO_ONE -> "-";
            case MANY_TO_MANY -> "<>";
            case ONE_TO_MANY -> null;
        };
    }
}

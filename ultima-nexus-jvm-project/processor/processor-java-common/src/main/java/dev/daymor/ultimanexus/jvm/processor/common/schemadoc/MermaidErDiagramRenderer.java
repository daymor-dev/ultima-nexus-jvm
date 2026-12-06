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

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Renders one or more {@link SchemaModel} instances into a
 * <a href="https://mermaid.js.org/syntax/entityRelationshipDiagram.html">Mermaid
 * entity-relationship diagram</a> using crow's-foot cardinality
 * notation.
 *
 * <p>
 * Each entity becomes a Mermaid entity block listing its columns with
 * the rendered SQL type and {@code PK} / {@code FK} key markers.
 * Relationships are emitted only when the relationship's target entity
 * is part of the rendered set, so a per-entity diagram never dangles a
 * reference to an entity it does not declare. The relationship line
 * reads naturally from the owning entity to the target, and the
 * cardinality glyphs follow the Mermaid convention (outermost glyph =
 * maximum, innermost = minimum).
 * </p>
 *
 * {@snippet :
 *
 * String diagram = new MermaidErDiagramRenderer().render(List.of(companyModel));
 * // erDiagram
 * // COMPANY {
 * // uuid id PK
 * // varchar name
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class MermaidErDiagramRenderer {

    /** Mermaid diagram-type directive. */
    private static final String HEADER = "erDiagram";

    /** Two-space indent for entity blocks. */
    private static final String INDENT = "  ";

    /** Four-space indent for attributes inside an entity block. */
    private static final String ATTR_INDENT = "    ";

    /** Marker appended to a primary-key attribute. */
    private static final String PK_MARKER = " PK";

    /** Marker appended to a foreign-key attribute. */
    private static final String FK_MARKER = " FK";

    /** Line separator used in the rendered diagram. */
    private static final String NL = "\n";

    /**
     * Renders the given models into a single Mermaid ER diagram.
     *
     * @param  models the entity models to render (rendered in the
     *                given order)
     * @return        the Mermaid diagram source text
     */
    public String render(final List<SchemaModel> models) {

        final Set<String> known = entityNames(models);
        final StringBuilder out = new StringBuilder(256);
        out.append(HEADER).append(NL);

        for (final SchemaModel model: models) {

            appendEntity(out, model);
        }

        for (final SchemaModel model: models) {

            appendRelationships(out, model, known);
        }
        return out.toString();
    }

    private static Set<String> entityNames(final List<SchemaModel> models) {

        return models.stream().map(SchemaModel::entityName).collect(Collectors.toUnmodifiableSet());
    }

    private static void appendEntity(final StringBuilder out, final SchemaModel model) {

        out.append(INDENT).append(entityToken(model.entityName())).append(" {").append(NL);

        for (final SchemaModel.Column column: model.columns()) {

            appendColumn(out, column);
        }
        out.append(INDENT).append('}').append(NL);
    }

    private static void appendColumn(final StringBuilder out, final SchemaModel.Column column) {

        out.append(ATTR_INDENT).append(sanitizeType(column.sqlType())).append(' ').append(column.name());

        if (column.primaryKey()) {

            out.append(PK_MARKER);
        } else if (column.foreignKey()) {

            out.append(FK_MARKER);
        }
        out.append(NL);
    }

    private static void appendRelationships(final StringBuilder out, final SchemaModel model, final Set<String> known) {

        for (final SchemaModel.Relationship relationship: model.relationships()) {

            if (!known.contains(relationship.targetEntity())) {

                continue;
            }
            out.append(INDENT)
                .append(entityToken(model.entityName()))
                .append(' ')
                .append(connector(relationship))
                .append(' ')
                .append(entityToken(relationship.targetEntity()))
                .append(" : ")
                .append(relationship.fieldName())
                .append(NL);
        }
    }

    private static String connector(final SchemaModel.Relationship relationship) {

        return switch (relationship.cardinality()) {

            case MANY_TO_ONE -> manyToOneConnector(relationship.optional());
            case ONE_TO_ONE -> oneToOneConnector(relationship.optional());
            case ONE_TO_MANY -> "||--o{";
            case MANY_TO_MANY -> "}o--o{";
        };
    }

    private static String manyToOneConnector(final boolean optional) {

        if (optional) {

            return "}o--||";
        }
        return "}|--||";
    }

    private static String oneToOneConnector(final boolean optional) {

        if (optional) {

            return "||--o|";
        }
        return "||--||";
    }

    private static String entityToken(final String entityName) {

        return entityName.toUpperCase(Locale.ROOT);
    }

    private static String sanitizeType(final String sqlType) {

        return sqlType.replace(' ', '_').replace("[]", "_array");
    }
}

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

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.ChildrenEditing;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * The ordered-children editors of a parent as a multiplatform client reaches them: one read and one replace per
 * collection that declared {@code CHILDREN_EDITOR}.
 *
 * <p>
 * The endpoints are the ones the child's stack generates beside the accessor the web editors use, so a Compose screen
 * edits the children through the parent's own read and write rules. The two Kotlin functions are rendered here, apart
 * from the operation plan the typed Java client shares, because their wire types are the multiplatform runtime's own
 * ({@code KmpChildEditor}, {@code KmpChildRow}) and the Java client has no peer of the UI contract to name.
 * </p>
 *
 * {@snippet :
 *
 * for (KmpChildrenEditors editor: KmpChildrenEditors.of(metadata)) {
 *
 *     String functions = editor.functions("    ", "/shelves");
 * }
 * }
 *
 * @param  collection the parent's collection field.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
record KmpChildrenEditors(String collection) {

    /** The runtime type the editor is answered as. */
    static final String EDITOR_TYPE = "KmpChildEditor";

    /** The runtime type of one row sent back. */
    static final String ROW_TYPE = "KmpChildRow";

    /**
     * The imports the functions need, in the client's import group.
     */
    static final String IMPORTS = "import {runtime}.KmpChildEditor\nimport {runtime}.KmpChildRow\n";

    /** The end of both client methods. */
    private static final String EDITOR_SUFFIX = "Editor";

    /**
     * The editors of the entity, in declaration order.
     *
     * @param  metadata the parent entity.
     * @return          one per collection declaring the editor; empty when it declares none.
     */
    static List<KmpChildrenEditors> of(final EntityMetadata metadata) {

        final List<KmpChildrenEditors> editors = new ArrayList<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship()) {

                final RelationshipDescriptor relationship = property.relationship();

                if (relationship.type() == RelationshipDescriptor.Type.ONE_TO_MANY
                    && relationship.codegen().childrenEditor()) {

                    editors.add(new KmpChildrenEditors(property.fieldName()));
                }
            }
        }
        return List.copyOf(editors);
    }

    /**
     * The imports the entity's client needs for its editors.
     *
     * <p>
     * Conditional because the build rejects an unused import and most entities have no editor to name these.
     * </p>
     *
     * @param  metadata the parent entity.
     * @param  runtime  the multiplatform client runtime package.
     * @return          the imports, or empty.
     */
    static String imports(final EntityMetadata metadata, final String runtime) {

        return GeneratedFragments.onlyIf(!of(metadata).isEmpty(), IMPORTS.replace("{runtime}", runtime));
    }

    /**
     * Returns the client method reading the editor.
     *
     * @return {@code read} and the collection, capitalised, then {@code Editor}.
     */
    String readMethod() {

        return "read" + NamingConventions.capitalize(collection) + EDITOR_SUFFIX;
    }

    /**
     * Returns the client method storing the list.
     *
     * @return {@code replace} and the collection, capitalised, then {@code Editor}.
     */
    String replaceMethod() {

        return "replace" + NamingConventions.capitalize(collection) + EDITOR_SUFFIX;
    }

    /**
     * Renders the read and the replace.
     *
     * @param  indent       the indent one nesting level adds.
     * @param  resourceBase the parent's resource path.
     * @return              the two Kotlin functions, each followed by a blank line.
     */
    String functions(final String indent, final String resourceBase) {

        final String path = resourceBase + ChildrenEditing.restPath(collection);

        return render(indent, readMethod(), "", "GET", path, "")
            + render(indent, replaceMethod(), indent + indent + "rows: List<" + ROW_TYPE + ">,\n", "PUT", path,
                "body = encodedBody(rows),");
    }

    private static String render(
        final String indent, final String method, final String extraParameter, final String httpMethod,
        final String path, final String bodyLine) {

        final String inner = indent + indent;
        final String argument = inner + indent;
        final StringBuilder source = new StringBuilder(512);

        source.append('\n')
            .append(indent)
            .append("public suspend fun ")
            .append(method)
            .append("(\n")
            .append(inner)
            .append("id: String,\n")
            .append(extraParameter)
            .append(indent)
            .append("): ")
            .append(EDITOR_TYPE)
            .append("? {\n")
            .append(inner)
            .append("val request = KmpClientRequest(\n")
            .append(argument)
            .append("method = KmpHttpMethod.")
            .append(httpMethod)
            .append(",\n")
            .append(argument)
            .append("service = SERVICE,\n")
            .append(argument)
            .append("pathTemplate = \"")
            .append(path)
            .append("\",\n")
            .append(argument)
            .append("pathVariables = mapOf(\"id\" to id),\n");

        if (!bodyLine.isEmpty()) {

            source.append(argument).append(bodyLine).append('\n');
        }
        return source.append(inner)
            .append(")\n")
            .append(inner)
            .append("return transport.sendForObject<")
            .append(EDITOR_TYPE)
            .append(">(request)\n")
            .append(indent)
            .append("}\n")
            .toString();
    }
}

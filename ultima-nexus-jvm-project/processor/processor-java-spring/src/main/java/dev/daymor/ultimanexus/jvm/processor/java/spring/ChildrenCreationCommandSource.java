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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.List;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.ChildrenCreation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Renders the command record a command line or a message is rebuilt into when a
 * parent is created together with its children.
 *
 * <p>
 * The record holds the parent and the children as domain models, named after the parent and the collection, and
 * reads as a {@code ParentWithChildren} so a transport can hand the two parts to the use case. The list is copied on
 * construction, so the record never exposes a list its caller can still change.
 * </p>
 *
 * {@snippet :
 *
 * var command = new ChildrenCreationCommandSource(childMeta, creation, "proc.Name");
 *
 * String source = command.source();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ChildrenCreationCommandSource {

    /** The import of {@code List}. */
    private static final String LIST_IMPORT = "java.util.List";

    /** The import of {@code @Generated}. */
    private static final String GENERATED_IMPORT = "javax.annotation.processing.Generated";

    /** The start of a list type. */
    private static final String LIST_OPEN = "List<";

    /** The contract a transport reads a rebuilt command through. */
    private static final ClassName PARENT_WITH_CHILDREN
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.writable", "ParentWithChildren");

    /** The child entity metadata. */
    private final EntityMetadata childMeta;

    /** What the parent declared. */
    private final ChildrenCreation creation;

    /** The processor name for {@code @Generated}. */
    private final String processorName;

    /**
     * Creates the renderer.
     *
     * @param childMeta     the child entity metadata
     * @param creation      what the parent declared
     * @param processorName the processor name for {@code @Generated}
     */
    public ChildrenCreationCommandSource(
        final EntityMetadata childMeta, final ChildrenCreation creation, final String processorName) {

        this.childMeta = childMeta;
        this.creation = creation;
        this.processorName = processorName;
    }

    /**
     * Returns the type of the command record a command line or a message is
     * rebuilt into, in the child's package.
     *
     * @param  childMeta the child entity metadata.
     * @param  creation  what the parent declared.
     * @return           the command type.
     */
    public static ClassName commandType(final EntityMetadata childMeta, final ChildrenCreation creation) {

        return ClassName.get(childMeta.packageName(), creation.baseName() + "Command");
    }

    /**
     * Returns the qualified name of the command record.
     *
     * @return the name to write {@link #source()} under.
     */
    public String name() {

        return commandType(childMeta, creation).canonicalName();
    }

    /**
     * Returns the command record's source: the parent and its children as domain
     * models, readable as a {@code ParentWithChildren} by a transport that has
     * rebuilt it.
     *
     * @return the record source, to be written under {@link #name()}.
     */
    public String source() {

        final ClassName type = commandType(childMeta, creation);
        final ClassName parentModel = creation.parentTypology().domainTypeOr(creation.parentSource());
        final ClassName childModel = DomainTypes.domainOf(childMeta);
        final String parent = creation.parentField();
        final String children = creation.collection();
        final StringBuilder out = new StringBuilder(768);
        header(out, type, List.of(LIST_IMPORT, GENERATED_IMPORT, PARENT_WITH_CHILDREN.canonicalName(),
            parentModel.canonicalName(), childModel.canonicalName()));
        declare(out, type);
        out.append('(')
            .append(parentModel.simpleName())
            .append(' ')
            .append(parent)
            .append(", ")
            .append(LIST_OPEN)
            .append(childModel.simpleName())
            .append("> ")
            .append(children)
            .append(") implements ParentWithChildren<")
            .append(parentModel.simpleName())
            .append(", ")
            .append(childModel.simpleName())
            .append("> {\n");
        appendCopyingConstructor(out, type, children);
        appendAccessor(out, "parent", parentModel.simpleName(), parent);
        appendAccessor(out, "children", LIST_OPEN + childModel.simpleName() + '>', children);
        return out.append("}\n").toString();
    }

    // A list component is copied on construction, so the record never exposes a list its caller can still change.
    private static void appendCopyingConstructor(final StringBuilder out, final ClassName type, final String list) {

        out.append("\n    public ")
            .append(type.simpleName())
            .append(" {\n\n        ")
            .append(list)
            .append(" = ")
            .append(list)
            .append(" == null ? null : List.copyOf(")
            .append(list)
            .append(");\n    }\n");
    }

    private static
        void appendAccessor(final StringBuilder out, final String method, final String type, final String field) {

        if (method.equals(field)) {

            return;
        }
        out.append("\n    @Override\n    public ")
            .append(type)
            .append(' ')
            .append(method)
            .append("() {\n\n        return ")
            .append(field)
            .append(";\n    }\n");
    }

    private static void header(final StringBuilder out, final ClassName type, final List<String> imports) {

        out.append("package ").append(type.packageName()).append(";\n\n");

        for (final String fqn: imports) {

            out.append("import ").append(fqn).append(";\n");
        }
    }

    private void declare(final StringBuilder out, final ClassName type) {

        out.append("\n@Generated(\"").append(processorName).append("\")\npublic record ").append(type.simpleName());
    }
}

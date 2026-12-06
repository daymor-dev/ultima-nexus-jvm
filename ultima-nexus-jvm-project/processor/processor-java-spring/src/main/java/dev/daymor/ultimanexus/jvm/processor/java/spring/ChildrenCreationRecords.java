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

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.ChildrenCreation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Renders the request and response records of a parent created together with its
 * children.
 *
 * <p>
 * The request carries the parent's request record and the list of the children's
 * request records, each validated with the groups of a single create. The
 * response carries the parent and the children as stored. Both sit in the child's
 * DTO package and are named after the parent and the collection.
 * </p>
 *
 * {@snippet :
 *
 * var records = new ChildrenCreationRecords(childMeta, creation, "proc.Name");
 *
 * String request = records.requestSource();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ChildrenCreationRecords {

    /** The import of {@code List}. */
    private static final String LIST_IMPORT = "java.util.List";

    /** The import of {@code @Generated}. */
    private static final String GENERATED_IMPORT = "javax.annotation.processing.Generated";

    /** The start of a list type. */
    private static final String LIST_OPEN = "List<";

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
    public ChildrenCreationRecords(
        final EntityMetadata childMeta, final ChildrenCreation creation, final String processorName) {

        this.childMeta = childMeta;
        this.creation = creation;
        this.processorName = processorName;
    }

    /**
     * Returns the type of the request record, in the child's DTO package.
     *
     * @param  childMeta the child entity metadata.
     * @param  creation  what the parent declared.
     * @return           the request type.
     */
    public static ClassName requestType(final EntityMetadata childMeta, final ChildrenCreation creation) {

        return ClassName.get(childMeta.bodyTypes().request().packageName(), creation.baseName() + "Request");
    }

    /**
     * Returns the type of the response record, in the child's DTO package.
     *
     * @param  childMeta the child entity metadata.
     * @param  creation  what the parent declared.
     * @return           the response type.
     */
    public static ClassName responseType(final EntityMetadata childMeta, final ChildrenCreation creation) {

        return ClassName.get(childMeta.bodyTypes().request().packageName(), creation.baseName() + "Response");
    }

    /**
     * Returns the qualified name of the request record.
     *
     * @return the name to write {@link #requestSource()} under.
     */
    public String requestName() {

        return requestType(childMeta, creation).canonicalName();
    }

    /**
     * Returns the qualified name of the response record.
     *
     * @return the name to write {@link #responseSource()} under.
     */
    public String responseName() {

        return responseType(childMeta, creation).canonicalName();
    }

    /**
     * Returns the request record's source: the parent's request and the list of
     * the children's requests, both validated together.
     *
     * @return the record source, to be written under {@link #requestName()}.
     */
    public String requestSource() {

        return record(requestType(childMeta, creation),
            new Component(creation.parentTypology().requestTypeOr(creation.parentSource()), false,
                creation.parentField(), true),
            new Component(childMeta.bodyTypes().request(), true, creation.collection(), true));
    }

    /**
     * Returns the response record's source: the parent and the children as
     * stored.
     *
     * @return the record source, to be written under {@link #responseName()}.
     */
    public String responseSource() {

        return record(responseType(childMeta, creation),
            new Component(creation.parentTypology().responseTypeOr(creation.parentSource()), false,
                creation.parentField(), false),
            new Component(childMeta.bodyTypes().response(), true, creation.collection(), false));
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

    private static void header(final StringBuilder out, final ClassName type, final List<String> imports) {

        out.append("package ").append(type.packageName()).append(";\n\n");

        for (final String fqn: imports) {

            out.append("import ").append(fqn).append(";\n");
        }
    }

    private void declare(final StringBuilder out, final ClassName type) {

        out.append("\n@Generated(\"").append(processorName).append("\")\npublic record ").append(type.simpleName());
    }

    private String record(final ClassName type, final Component parent, final Component children) {

        final StringBuilder out = new StringBuilder(512);
        header(out, type, imports(parent, children));
        declare(out, type);
        out.append("(\n");
        appendComponent(out, parent);
        out.append(",\n");
        appendComponent(out, children);
        out.append("\n) {\n");
        appendCopyingConstructor(out, type, children.name());
        out.append("}\n");
        return out.toString();
    }

    private static void appendComponent(final StringBuilder out, final Component component) {

        out.append("        ");

        if (component.validated()) {

            out.append("@NotNull @Valid ");
        }
        out.append(component.typeName()).append(' ').append(component.name());
    }

    private static List<String> imports(final Component parent, final Component children) {

        final List<String> imports = new ArrayList<>();
        imports.add(GENERATED_IMPORT);
        imports.add(LIST_IMPORT);

        if (parent.validated()) {

            imports.add("jakarta.validation.Valid");
            imports.add("jakarta.validation.constraints.NotNull");
        }
        imports.add(parent.element().canonicalName());
        imports.add(children.element().canonicalName());
        return imports.stream().distinct().sorted().toList();
    }

    /**
     * One component of a rendered record.
     *
     * @param element   the type of the component, or of each element when it is a list.
     * @param list      whether the component is a list of the element.
     * @param name      the component's name.
     * @param validated whether the component is required and validated.
     */
    private record Component(ClassName element, boolean list, String name, boolean validated) {

        String typeName() {

            if (list) {

                return LIST_OPEN + element.simpleName() + '>';
            }
            return element.simpleName();
        }
    }
}

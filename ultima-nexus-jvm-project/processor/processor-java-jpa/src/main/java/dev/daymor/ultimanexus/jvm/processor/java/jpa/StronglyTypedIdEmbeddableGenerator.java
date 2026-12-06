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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * Produces the JPA {@code @Embeddable} wrapper for a strongly-typed
 * identifier (e.g. {@code CompanyIdEmbeddable}) as a single-component
 * Java record.
 *
 * <p>
 * The wrapper is emitted as a record rather than a hand-built class
 * for two reasons. First, an {@code @Embeddable} record is the
 * Hibernate-recommended form for an {@code @EmbeddedId}: the record
 * supplies the canonical constructor, accessor, {@code equals} and
 * {@code hashCode} Hibernate needs for an identifier. Second, the
 * record round-trips as a nested {@code {"value": ...}} object in both
 * Jackson and DSL-JSON natively, with no serializer-specific
 * annotation, so under the {@code NONE} DTO topology (where the entity
 * is the wire shape) the identifier appears as
 * {@code "id": {"value": "<uuid>"}}. Under {@code SPLIT} / {@code SINGLE}
 * the embeddable never reaches the wire — the generated mapper bridges
 * it to the flat user-facing id type.
 * </p>
 *
 * <p>
 * The record implements {@link java.lang.Comparable} so it satisfies
 * the {@code Identifiable} id-type bound when it is used as the
 * identifier type end-to-end (the {@code NONE} DTO topology). The inner
 * component carries a plain {@code @Column}; an {@code @EmbeddedId}
 * identifier is assigned by the caller, not generated, so no
 * id-generation annotation is emitted. The record source is produced
 * as raw text because JavaPoet 1.x cannot model record declarations.
 * </p>
 *
 * {@snippet :
 *
 * StronglyTypedIdEmbeddableGenerator gen = new StronglyTypedIdEmbeddableGenerator("com.example", "CompanyIdEmbeddable",
 *     "value", TypeName.get(UUID.class), "id", "proc.Name");
 *
 * String source = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StronglyTypedIdEmbeddableGenerator {

    /** The package name for the generated embeddable. */
    private final String packageName;

    /** The simple name of the generated embeddable. */
    private final String embeddableName;

    /** The single component name (e.g. {@code value}). */
    private final String componentName;

    /** The component value type (fully-qualified). */
    private final TypeName componentType;

    /** The resolved {@code @Column} name. */
    private final String columnName;

    /** The processor canonical name for {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a new generator.
     *
     * @param packageName    the package for the generated embeddable
     * @param embeddableName the simple embeddable name
     * @param componentName  the record component name
     * @param componentType  the record component type
     * @param columnName     the resolved {@code @Column} name
     * @param processorName  the processor canonical name
     */
    StronglyTypedIdEmbeddableGenerator(
        final String packageName, final String embeddableName, final String componentName, final TypeName componentType,
        final String columnName, final String processorName) {

        this.packageName = packageName;
        this.embeddableName = embeddableName;
        this.componentName = componentName;
        this.componentType = componentType;
        this.columnName = columnName;
        this.processorName = processorName;
    }

    /**
     * Generates the fully-qualified embeddable record source.
     *
     * @return the source text of the embeddable record
     */
    String generate() {

        final String componentTypeSource = componentType.toString();
        return "package "
            + packageName
            + ";\n\n"
            + "import java.io.Serializable;\n\n"
            + "import jakarta.persistence.Column;\n"
            + "import jakarta.persistence.Embeddable;\n"
            + "import javax.annotation.processing.Generated;\n\n"
            + "@Embeddable\n"
            + "@Generated(\""
            + processorName
            + "\")\n"
            + "public record "
            + embeddableName
            + "(@Column(name = \""
            + columnName
            + "\", nullable = false) "
            + componentTypeSource
            + " "
            + componentName
            + ")\n"
            + "    implements Serializable, Comparable<"
            + embeddableName
            + "> {\n\n"
            + "    @Override\n"
            + "    public int compareTo(final "
            + embeddableName
            + " other) {\n\n"
            + "        return "
            + componentName
            + ".compareTo(other."
            + componentName
            + "());\n"
            + "    }\n"
            + "}\n";
    }

    /**
     * Returns the resolved snake-cased column name for the inner
     * component, honouring an explicit override.
     *
     * @param  componentName the inner component field name
     * @param  override      the column-name override, or empty string
     *                       when none is configured
     * @return               the resolved column name
     */
    static String resolveColumnName(final String componentName, final String override) {

        if (!override.isEmpty()) {

            return override;
        }
        return NamingConventions.toSnakeCase(componentName);
    }

    /**
     * Returns the fully qualified name of the generated embeddable.
     *
     * @return the embeddable FQN
     */
    String qualifiedName() {

        return packageName + "." + embeddableName;
    }

    /**
     * Returns the embeddable class name.
     *
     * @return the embeddable class name
     */
    ClassName embeddableClassName() {

        return ClassName.get(packageName, embeddableName);
    }
}

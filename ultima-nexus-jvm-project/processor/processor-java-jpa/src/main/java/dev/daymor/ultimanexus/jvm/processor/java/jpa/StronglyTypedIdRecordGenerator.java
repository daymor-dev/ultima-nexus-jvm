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

/**
 * Produces the plain domain record source (e.g.
 * {@code CompanyId}) that wraps the id value for an entity
 * marked {@code @Id(stronglyTyped = true)}.
 *
 * <p>
 * The record source is emitted as raw text because JavaPoet 1.x
 * cannot model record declarations. The record is intentionally
 * free of JPA annotations: users write domain code against this
 * record, and the framework-emitted
 * {@code CompanyIdEmbeddable} handles persistence.
 * </p>
 *
 * {@snippet :
 *
 * StronglyTypedIdRecordGenerator gen
 *     = new StronglyTypedIdRecordGenerator("com.example", "CompanyId", "value", TypeName.get(UUID.class), "proc.Name");
 *
 * String source = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StronglyTypedIdRecordGenerator {

    /** The package name for the generated record. */
    private final String packageName;

    /** The simple name of the generated record. */
    private final String recordName;

    /** The single component name. */
    private final String componentName;

    /** The component value type (fully-qualified). */
    private final TypeName componentType;

    /** The processor canonical name for {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a new generator.
     *
     * @param packageName   the package for the generated record
     * @param recordName    the simple record name
     * @param componentName the record component name
     * @param componentType the record component type
     * @param processorName the processor canonical name
     */
    StronglyTypedIdRecordGenerator(
        final String packageName, final String recordName, final String componentName, final TypeName componentType,
        final String processorName) {

        this.packageName = packageName;
        this.recordName = recordName;
        this.componentName = componentName;
        this.componentType = componentType;
        this.processorName = processorName;
    }

    /**
     * Generates the fully-qualified record source.
     *
     * @return the source text of the record
     */
    String generate() {

        final String componentTypeSource = componentType.toString();
        return "package "
            + packageName
            + ";\n\n"
            + "import javax.annotation.processing.Generated;\n\n"
            + "@Generated(\""
            + processorName
            + "\")\n"
            + "public record "
            + recordName
            + "("
            + componentTypeSource
            + " "
            + componentName
            + ") {}\n";
    }

    /**
     * Returns the fully qualified class name of the generated
     * record.
     *
     * @return the record class name
     */
    ClassName recordClassName() {

        return ClassName.get(packageName, recordName);
    }

    /**
     * Returns the fully qualified name of the record.
     *
     * @return the record FQN
     */
    String qualifiedName() {

        return packageName + "." + recordName;
    }
}

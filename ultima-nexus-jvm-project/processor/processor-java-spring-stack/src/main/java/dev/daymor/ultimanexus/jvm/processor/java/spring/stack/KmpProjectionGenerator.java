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
import java.util.Objects;

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinTypeNames;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionDescriptor;

/**
 * Renders the client-side Kotlin peer of a named projection record.
 *
 * <p>
 * The typed client decodes the answer of a projection endpoint into the projection type, but the Java record lives in
 * the server module, which a multiplatform client never sees. The peer is a {@code @Serializable} data class declared
 * under the same qualified name as the Java record, so the generated client resolves it exactly as it resolves the
 * entity's body, with every component nullable and defaulted like the body's properties: a field the server did not
 * send still decodes.
 * </p>
 *
 * {@snippet :
 *
 * KmpProjectionGenerator generator = new KmpProjectionGenerator(metadata, descriptor,
 *     List.of(new KmpProjectionGenerator.Component("label", ClassName.get(String.class))));
 *
 * String source = generator.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class KmpProjectionGenerator {

    /** The Kotlin source with its placeholders. */
    private static final String HEADER_TEMPLATE
        = """
          package {package}

          import kotlinx.serialization.Serializable

          /** The `{name}` view of a `{entity}`: the fields the projection selects. */
          @Serializable
          public data class {name}(
          {properties})
          """;

    /** The default every property takes, so an absent field still decodes. */
    private static final String PROPERTY_SUFFIX = " = null,";

    /** The entity the projection views. */
    private final EntityMetadata metadata;

    /** The projection's descriptor. */
    private final ProjectionDescriptor descriptor;

    /** The record's components. */
    private final List<Component> components;

    /**
     * Creates the generator of one projection's peer.
     *
     * @param metadata   the entity the projection views.
     * @param descriptor the projection's resolved descriptor.
     * @param components the projection record's components, in declaration order.
     */
    public KmpProjectionGenerator(
        final EntityMetadata metadata, final ProjectionDescriptor descriptor, final List<Component> components) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.descriptor = Objects.requireNonNull(descriptor, "descriptor");
        this.components = List.copyOf(Objects.requireNonNull(components, "components"));
    }

    /**
     * The package of the peer: that of the Java projection record, so both share one qualified name.
     *
     * @return the package name.
     */
    public String packageName() {

        return descriptor.projectionType().packageName();
    }

    /**
     * The peer's file name.
     *
     * @return the Kotlin file name, including its extension.
     */
    public String fileName() {

        return descriptor.projectionSimpleName() + ".kt";
    }

    /**
     * Renders the Kotlin source.
     *
     * @return the source text.
     */
    public String generate() {

        final List<String> rendered = new ArrayList<>(components.size());

        for (final Component component: components) {

            rendered.add("    val "
                + component.name()
                + ": "
                + KotlinTypeNames.renderNullable(component.type())
                + PROPERTY_SUFFIX);
        }
        return HEADER_TEMPLATE.replace("{package}", packageName())
            .replace("{name}", descriptor.projectionSimpleName())
            .replace("{entity}", metadata.entitySimpleName())
            .replace("{properties}", String.join("\n", rendered) + '\n');
    }

    /**
     * One component of the projection record.
     *
     * {@snippet :
     *
     * var label = new KmpProjectionGenerator.Component("label", ClassName.get(String.class));
     * }
     *
     * @param name the component name.
     * @param type the component's Java type.
     */
    public record Component(String name, TypeName type) {

        /**
         * Canonical constructor performing null validation.
         *
         * @param name the component name.
         * @param type the component's Java type.
         */
        public Component {

            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(type, "type");
        }
    }
}

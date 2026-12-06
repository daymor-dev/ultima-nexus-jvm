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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Emits a Kotlin peer for every enum a multiplatform DTO references.
 *
 * <p>
 * The generated DTOs and screens name the entity's enum types by their
 * qualified Java names, but the Java declarations live in a module the
 * multiplatform compiler never sees — exactly the gap the DTOs themselves
 * close. Without a peer, an entity with one enum field produces shared code
 * that cannot compile, a whole toolchain away from the declaration at fault.
 * The peer carries the same package, name and constants, so the references
 * the other generators render resolve unchanged.
 * </p>
 *
 * <p>
 * Peers are emitted per entity but the same enum shared by several entities
 * lands on the same file with the same content, so the last write is
 * indistinguishable from the first — no cross-entity coordination is needed
 * to keep the output deterministic.
 * </p>
 *
 * {@snippet :
 * KmpEnumGenerator generator = new KmpEnumGenerator(metadata, environment);
 *
 * generator.emitInto(output);
 * }
 *
 * @author Malcolm Rozé
 * @see    KmpDtoGenerator
 * @since  0.9.0
 */
public final class KmpEnumGenerator {

    /** The whole peer file: package, codec import, and the constants. */
    private static final String TEMPLATE = """
                                           package {package}

                                           import kotlinx.serialization.Serializable

                                           /**
                                            * Multiplatform peer of the `{name}` enum.
                                            *
                                            * Do not edit; regenerated on every build.
                                            */
                                           @Serializable
                                           public enum class {name} {
                                           {constants}}
                                           """;

    /** The indentation of one constant. */
    private static final String CONSTANT_INDENT = "    ";

    /** The entity whose enum fields need peers. */
    private final EntityMetadata metadata;

    /** The host compiler services resolving each enum's constants. */
    private final SourceEnvironment environment;

    /**
     * Creates a generator for one entity's enum peers.
     *
     * @param metadata    the entity whose enum fields need peers.
     * @param environment the host compiler services resolving the constants.
     */
    public KmpEnumGenerator(final EntityMetadata metadata, final SourceEnvironment environment) {

        this.metadata = metadata;
        this.environment = environment;
    }

    /**
     * Writes one peer file per distinct enum the entity's properties declare.
     *
     * <p>
     * A nested enum is reported as an error rather than emitted: Kotlin
     * cannot re-declare a type inside a Java outer class, so its qualified
     * name cannot be made to resolve in the shared source set. Declaring the
     * enum top-level is the supported shape.
     * </p>
     *
     * @param output the multiplatform source destination.
     */
    public void emitInto(final KmpOutput output) {

        for (final ClassName enumType: enumTypes()) {

            if (enumType.enclosingClassName() != null) {

                reportNested(enumType);
                continue;
            }
            environment.findType(enumType.canonicalName())
                .ifPresent(source -> output.write(enumType.packageName(), enumType.simpleName() + ".kt",
                    render(enumType, source.enumConstantNames())));
        }
    }

    private Set<ClassName> enumTypes() {

        final Set<ClassName> types = new LinkedHashSet<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isEnum() && property.type() instanceof final ClassName name) {

                types.add(name);
            }
        }
        return types;
    }

    private static String render(final ClassName enumType, final List<String> constantNames) {

        final StringBuilder constants = new StringBuilder(64);

        for (final String constant: constantNames) {

            constants.append(CONSTANT_INDENT).append(constant).append(",\n");
        }
        // Placeholders are substituted rather than formatted: a format string would have to spell
        // its line breaks as %n, which resolves to the platform separator and would make the
        // generated source differ between the machines that build it.
        return TEMPLATE.replace("{package}", enumType.packageName())
            .replace("{constants}", constants.toString())
            .replace("{name}", enumType.simpleName());
    }

    private void reportNested(final ClassName enumType) {

        environment.findType(metadata.sourceTypeName().canonicalName())
            .ifPresent(source -> environment.error("The enum "
                + enumType.canonicalName()
                + " is nested, so its multiplatform peer cannot be generated: Kotlin cannot declare a type "
                + "inside a Java class, and the shared screens name the enum by its qualified name. Declare "
                + "the enum as a top-level type.", source));
    }
}

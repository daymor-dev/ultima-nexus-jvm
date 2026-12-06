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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.DtoTarget;
import dev.daymor.ultimanexus.jvm.processor.common.DtoMembership;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinTypeNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Emits an entity's request and response bodies as multiplatform Kotlin.
 *
 * <p>
 * The generated multiplatform client and screens are typed against the
 * entity's DTOs, and the JVM ones cannot serve: they are Java classes in a
 * module the multiplatform compiler never sees, and they carry Jakarta
 * validation and Swagger annotations that do not exist off the JVM. The
 * multiplatform side therefore needs its own pair, emitted through the same
 * channel as everything else it consumes.
 * </p>
 *
 * <p>
 * A relationship is carried as a {@code KmpReference} — the related record
 * reduced to its id. That is the object the server sends and accepts, so a
 * bare id could neither be sent nor decoded; and the related type is a JVM
 * class the multiplatform compiler never sees, with a Kotlin peer only when
 * it too is annotated for client generation, so naming it would compile for
 * some entities and not others.
 * </p>
 *
 * <p>
 * They are plain {@code @Serializable} data classes — no behaviour, because
 * every rule they could carry already lives on the server that validates them
 * and in the generated form that collects them. Every property is nullable
 * with a default so a body a backend has not filled in still decodes, matching
 * the tolerant codec the client is configured with.
 * </p>
 *
 * {@snippet :
 * KmpDtoGenerator generator = new KmpDtoGenerator(metadata, membership);
 *
 * output.write(generator.packageName(), generator.fileName(), generator.generate());
 * }
 *
 * @author Malcolm Rozé
 * @see    KmpClientGenerator
 * @since  0.9.0
 */
public final class KmpDtoGenerator {

    /** The file the generated bodies are written to. */
    private static final String FILE_SUFFIX = "Dto.kt";

    /**
     * The file header: package declaration and the serialization import. No trailing blank line: every body opens
     * with the one that separates it from what precedes it.
     */
    private static final String HEADER_TEMPLATE = """
                                                  package {package}

                                                  import kotlinx.serialization.Serializable
                                                  """;

    /** One generated body. */
    private static final String CLASS_TEMPLATE = """

                                                 /**
                                                  * {docs}
                                                  *
                                                  * Do not edit; regenerated on every build.
                                                  */
                                                 @Serializable
                                                 public data class {name}(
                                                 {properties})
                                                 """;

    /** Tail of the documentation on a body a write sends. */
    private static final String SENDS_SUFFIX = "` sends.";

    /** Tail of every rendered property: nullable, defaulted, and comma-terminated. */
    private static final String PROPERTY_SUFFIX = " = null,";

    /** The entity the bodies are generated for. */
    private final EntityMetadata metadata;

    /** Which properties the server's own records carry, per target. */
    private final DtoMembership membership;

    /**
     * Creates a generator for an entity's multiplatform request and response
     * bodies.
     *
     * @param metadata   the entity the bodies are generated for.
     * @param membership which properties the server's records carry, per
     *                   target. The multiplatform record is a projection of
     *                   the Java one from this single source: walking the
     *                   entity's properties a second time is what previously
     *                   put members on the Kotlin record that the server
     *                   record does not have, leaving a field that is dropped
     *                   on write and decodes to {@code null} on read for as
     *                   long as it exists.
     */
    public KmpDtoGenerator(final EntityMetadata metadata, final DtoMembership membership) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.membership = Objects.requireNonNull(membership, "membership");
    }

    /**
     * Returns the package the generated bodies are emitted into.
     *
     * <p>
     * The same package the JVM DTOs use, because the generated client and
     * screens name them by that package — the two never meet in one
     * compilation, so there is no collision to avoid.
     * </p>
     *
     * @return the DTO package.
     */
    public String packageName() {

        return DomainTypes.responseOf(metadata).packageName();
    }

    /**
     * Returns the generated file name.
     *
     * @return the Kotlin file name.
     */
    public String fileName() {

        return metadata.entitySimpleName() + FILE_SUFFIX;
    }

    /**
     * Renders the request and response bodies.
     *
     * @return the generated Kotlin source.
     */
    public String generate() {

        // Placeholders are substituted rather than formatted: a format string would have to spell
        // its line breaks as %n, which resolves to the platform separator and would make the
        // generated source differ between the machines that build it.
        final String entity = metadata.entitySimpleName();
        final StringBuilder source = new StringBuilder(HEADER_TEMPLATE.replace("{package}", packageName()));

        // Deduplicated by name, because the three accessors do not always answer three distinct
        // types: an entity with no dedicated write shape uses one type for all of them, and
        // emitting that name more than once would not compile. The response is rendered first so
        // the shared type keeps the id.
        final Set<String> emitted = new LinkedHashSet<>();

        appendOnce(source, emitted, DomainTypes.responseOf(metadata).simpleName(),
            "What the server returns for a `" + entity + "`.", DtoTarget.RESPONSE);
        appendOnce(source, emitted, DomainTypes.requestOf(metadata).simpleName(),
            "What a write of a `" + entity + SENDS_SUFFIX, DtoTarget.REQUEST);
        appendOnce(source, emitted, DomainTypes.patchRequestOf(metadata).simpleName(),
            "What a partial update of a `" + entity + SENDS_SUFFIX, DtoTarget.PATCH_REQUEST);

        return source.toString();
    }

    private void appendOnce(
        final StringBuilder source, final Set<String> emitted, final String name, final String docs,
        final DtoTarget target) {

        if (emitted.add(name)) {

            source.append(body(name, docs, target));
        }
    }

    private String body(final String name, final String docs, final DtoTarget target) {

        return CLASS_TEMPLATE.replace("{properties}", properties(target))
            .replace("{docs}", docs)
            .replace("{name}", name);
    }

    // Every property is nullable with a default, so a body missing a field the backend did not
    // send still decodes rather than failing the whole response.
    private String properties(final DtoTarget target) {

        final List<String> rendered = new ArrayList<>();

        if (membership.includesIn(DtoMembershipPlan.ID_FIELD, target)) {

            rendered.add("    val id: " + KotlinTypeNames.renderNullable(metadata.idType()) + PROPERTY_SUFFIX);
        }

        for (final PropertyDescriptor property: metadata.properties()) {

            if (membership.includesIn(property.fieldName(), target)) {

                rendered.add("    val " + property.fieldName() + ": " + propertyType(property) + PROPERTY_SUFFIX);
            }
        }

        // A versioned entity's response publishes the row's version, the same value the ETag header of a
        // single-row read carries: it is what an offline client stores with the row and sends back as
        // If-Match. The record lists it only when the entity does not declare a version of its own.
        if (target == DtoTarget.RESPONSE && VersionExposure.modelCarriesVersion(metadata) && !declaresVersion()) {

            rendered.add("    val version: Long?" + PROPERTY_SUFFIX);
        }

        // A body with no members at all would render `data class X()`, which Kotlin rejects for a
        // data class. Nothing legitimately reaches this — every target keeps at least one member —
        // but emitting uncompilable source is the wrong way to find out.
        if (rendered.isEmpty()) {

            return "";
        }
        return String.join("\n", rendered) + '\n';
    }

    private boolean declaresVersion() {

        return metadata.properties().stream().anyMatch(property -> "version".equals(property.fieldName()));
    }

    /**
     * Returns the Kotlin type a property is carried as.
     *
     * <p>
     * A relationship is carried as a {@code KmpReference} rather than as the
     * related type or as a bare id. The wire shape is the related record as
     * an object, so a bare id could neither be sent nor decoded; and the
     * related type is a JVM class the multiplatform compiler never sees, with
     * a Kotlin peer only when it is itself annotated for client generation,
     * so naming it would emit a body that compiles for some entities and not
     * others. A reference is closed over the runtime's own types, sends
     * exactly what the server accepts, and decodes from what it returns
     * because the client's JSON ignores the keys it does not name.
     * </p>
     *
     * @param  property the property being rendered.
     * @return          the nullable Kotlin type.
     */
    private String propertyType(final PropertyDescriptor property) {

        final RelationshipDescriptor relationship = property.relationship();

        if (relationship == null) {

            return KotlinTypeNames.renderNullable(property.type());
        }

        if (relationship.isCollection()) {

            return "Set<" + ClientClassNames.KMP_REFERENCE + ">?";
        }
        return ClientClassNames.KMP_REFERENCE + '?';
    }
}

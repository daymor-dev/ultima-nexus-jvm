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

package dev.daymor.ultimanexus.jvm.processor.java.graphql;

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Writes an entity's generated {@code .graphqls} schema fragment.
 *
 * <p>
 * The file lands in {@code graphql/} on the classpath, which is where
 * Spring for GraphQL looks by default — so the schema an application
 * serves is exactly the one the generator emitted, with nothing to
 * register by hand.
 * </p>
 *
 * <p>
 * Unlike a best-effort documentation artefact, a missing schema means
 * the resolvers have no fields to bind to and the application fails at
 * startup. A write failure is therefore propagated rather than swallowed.
 * </p>
 *
 * {@snippet :
 *
 * GraphQlSchemaWriter.writeIfExposed(environment, metadata, queryConfig, origin);
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlSchemaRenderer
 * @since  0.9.0
 */
public final class GraphQlSchemaWriter {

    /** The classpath directory Spring for GraphQL loads schema files from. */
    public static final String SCHEMA_DIR = "graphql";

    /** The extension of a generated schema fragment. */
    public static final String SCHEMA_EXTENSION = ".graphqls";

    /** The name reported when the environment is missing. */
    private static final String ENVIRONMENT = "environment";

    /** The name reported when the entity metadata is missing. */
    private static final String METADATA = "metadata";

    private GraphQlSchemaWriter() {

        // Not instantiable
    }

    /**
     * Writes the entity's schema fragment when it exposes a GraphQL
     * surface, reporting a write failure as a compilation error.
     *
     * <p>
     * A missing schema is not a cosmetic loss: the generated resolvers
     * would have no fields to bind to and the application would fail at
     * startup with a message pointing at the engine rather than at the
     * build. Failing here names the entity that could not be written.
     * </p>
     *
     * @param environment the environment the resource is written
     *                    through.
     * @param metadata    the entity whose schema is written.
     * @param queryConfig the entity's resolved query configuration.
     * @param origin      the declaration a failure is reported against.
     */
    public static void writeIfExposed(
        final SourceEnvironment environment, final EntityMetadata metadata, final QueryConfig queryConfig,
        final SourceElement origin) {

        Objects.requireNonNull(environment, ENVIRONMENT);
        Objects.requireNonNull(metadata, METADATA);

        if (!metadata.adapterPlan().hasGraphQlInput()) {

            return;
        }

        noteUnbatchableCollections(environment, metadata, origin);
        writeRootsOnce(environment, origin);
        write(environment, metadata, queryConfig, origin);
    }

    /**
     * Notes each collection the schema cannot publish.
     *
     * <p>
     * Batching a to-many means querying the related rows by the field
     * that points back at the parent, so a unidirectional collection has
     * nothing to filter on and is left out. Saying so at compile time is
     * what keeps a missing field from looking like a generator bug —
     * silently omitting it would leave the author guessing.
     * </p>
     *
     * <p>
     * Reported as a note rather than a warning on purpose: a
     * unidirectional collection is a legitimate mapping, and a build that
     * treats warnings as errors would otherwise refuse to compile an
     * application that has done nothing wrong.
     * </p>
     *
     * @param environment the environment the note is reported through.
     * @param metadata    the entity whose schema is written.
     * @param origin      the declaration the note is attached to.
     */
    private static void noteUnbatchableCollections(
        final SourceEnvironment environment, final EntityMetadata metadata, final SourceElement origin) {

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (relationship == null || !relationship.isCollection() || hasBackReference(relationship)) {

                continue;
            }
            environment.note("The GraphQL schema omits the '"
                + property.fieldName()
                + "' collection because it is unidirectional: resolving it for a page of "
                + metadata.entitySimpleName()
                + " would cost one query per row. Make the relationship bidirectional (set mappedBy on "
                + "this side and add the matching reference on "
                + relationship.targetSourceType().simpleName()
                + ") to have it published as a batched field.", origin);
        }
    }

    private static boolean hasBackReference(final RelationshipDescriptor relationship) {

        return !relationship.mappedBy().isEmpty();
    }

    /**
     * Writes the shared root fragment unless it already exists.
     *
     * <p>
     * The roots are declared once for the whole schema, but every entity
     * needs them present, so each one attempts the write and all but the
     * first are absorbed here. The attempt is what detects the duplicate:
     * the filer refuses to reopen a resource it created earlier in the
     * same run even when the file is already on disk from a previous
     * build, so probing the filesystem first cannot tell the two cases
     * apart. Letting the create fail keeps the writer stateless, which
     * matters because one JVM compiles many modules in a build.
     * </p>
     *
     * @param  environment the environment the resource is written through.
     * @param  origin      the declaration that requested the roots.
     * @return             {@code true} when this call wrote the roots,
     *                     {@code false} when another entity already had.
     */
    static boolean writeRootsOnce(final SourceEnvironment environment, final SourceElement origin) {

        return environment.output()
            .writeResourceOnce(SCHEMA_DIR + '/' + GraphQlRootSchema.FILE_NAME, GraphQlRootSchema.CONTENT, origin);
    }

    /**
     * Writes the entity's schema fragment.
     *
     * @param environment the environment the resource is written through.
     * @param metadata    the entity whose schema is written.
     * @param queryConfig the entity's resolved query configuration.
     * @param origin      the declaration the schema was generated from.
     */
    public static void write(
        final SourceEnvironment environment, final EntityMetadata metadata, final QueryConfig queryConfig,
        final SourceElement origin) {

        Objects.requireNonNull(environment, ENVIRONMENT);
        Objects.requireNonNull(metadata, METADATA);

        final GraphQlSchemaRenderer renderer = new GraphQlSchemaRenderer(metadata, queryConfig);
        environment.output()
            .writeResource(SCHEMA_DIR + '/' + renderer.surface().typeName() + SCHEMA_EXTENSION, renderer.render(),
                origin);
    }
}

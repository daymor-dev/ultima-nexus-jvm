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

package dev.daymor.ultimanexus.jvm.processor.java.grpc;

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Writes an entity's generated {@code .proto} file.
 *
 * <p>
 * The file lands in {@code proto/} in the class output, which is where
 * the build's protobuf compilation step reads it from to produce the
 * message and stub classes. Unlike a schema an engine loads at runtime, a
 * {@code .proto} is consumed at build time — so it is emitted in a
 * dedicated pass that runs before the compilation which needs the stubs.
 * </p>
 *
 * <p>
 * A missing {@code .proto} means the service implementation has no base
 * class to extend and the module does not compile. A write failure is
 * therefore propagated rather than swallowed.
 * </p>
 *
 * {@snippet :
 *
 * GrpcProtoWriter.write(filer, metadata, bulkConfig);
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcProtoRenderer
 * @since  0.9.0
 */
public final class GrpcProtoWriter {

    /** The class-output directory the generated {@code .proto} files land in. */
    public static final String PROTO_DIR = "proto";

    /** The extension of a generated protobuf file. */
    public static final String PROTO_EXTENSION = ".proto";

    /** The name reported when the environment is missing. */
    private static final String ENVIRONMENT = "environment";

    /** The name reported when the entity metadata is missing. */
    private static final String METADATA = "metadata";

    /** Opens every note naming a field the contract leaves out. */
    private static final String OMITS_PREFIX = "The gRPC contract omits the '";

    private GrpcProtoWriter() {

        // Not instantiable
    }

    /**
     * Writes the entity's {@code .proto} when it exposes a gRPC surface,
     * reporting a write failure as a compilation error.
     *
     * @param environment the environment the resource is written
     *                    through.
     * @param metadata    the entity whose contract is written.
     * @param origin      the declaration a failure is reported against.
     * @param bulkConfig  the entity's resolved bulk configuration,
     *                    deciding whether the batch procedure is
     *                    declared.
     */
    public static void writeIfExposed(
        final SourceEnvironment environment, final EntityMetadata metadata, final SourceElement origin,
        final BulkConfig bulkConfig) {

        Objects.requireNonNull(environment, ENVIRONMENT);
        Objects.requireNonNull(metadata, METADATA);

        if (!metadata.adapterPlan().hasGrpcInput()) {

            return;
        }

        noteOmittedCollections(environment, metadata, origin);
        write(environment, metadata, origin, bulkConfig);
    }

    /**
     * Notes each collection the contract does not publish.
     *
     * <p>
     * protobuf has no lazy reference, so a repeated message field would
     * either force the whole object graph onto every response or publish
     * a field that is always empty. Saying so at compile time is what
     * keeps a missing field from looking like a generator bug — silently
     * omitting it would leave the author guessing.
     * </p>
     *
     * <p>
     * Reported as a note rather than a warning on purpose: a collection
     * is a legitimate mapping, and a build that treats warnings as errors
     * would otherwise refuse to compile an application that has done
     * nothing wrong.
     * </p>
     *
     * @param environment the environment the note is reported through.
     * @param metadata    the entity whose contract is written.
     * @param origin      the declaration the note is attached to.
     */
    private static void noteOmittedCollections(
        final SourceEnvironment environment, final EntityMetadata metadata, final SourceElement origin) {

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (relationship == null || !relationship.isCollection()) {

                continue;
            }
            environment.note(OMITS_PREFIX
                + property.fieldName()
                + "' collection: a protobuf message has no lazy reference, so the rows would have to be "
                + "embedded in every response. Read them through the "
                + relationship.targetSourceType().simpleName()
                + " service instead, filtering on the field that points back at "
                + metadata.entitySimpleName()
                + ".", origin);
        }
    }

    /**
     * Writes the entity's {@code .proto}.
     *
     * <p>
     * Nothing is written when the entity's wire records cannot be resolved:
     * the exposure precondition reports why when the service is generated,
     * and a contract describing messages no service could serve would only
     * hide that error behind a later one.
     * </p>
     *
     * @param environment the environment the resource is written through.
     * @param metadata    the entity whose contract is written.
     * @param origin      the declaration the contract was generated from.
     * @param bulkConfig  the entity's resolved bulk configuration.
     */
    public static void write(
        final SourceEnvironment environment, final EntityMetadata metadata, final SourceElement origin,
        final BulkConfig bulkConfig) {

        Objects.requireNonNull(environment, ENVIRONMENT);
        Objects.requireNonNull(metadata, METADATA);

        GrpcWireShapes.resolve(metadata, environment).ifPresent(wire -> {

            noteOmittedLinks(environment, metadata, wire, origin);
            final GrpcProtoRenderer renderer = new GrpcProtoRenderer(metadata, bulkConfig, wire);
            environment.output()
                .writeResource(PROTO_DIR + '/' + renderer.surface().messageName() + PROTO_EXTENSION, renderer.render(),
                    origin);
        });
    }

    /**
     * Notes each to-one link a DTO topology keeps off the contract.
     *
     * <p>
     * The response record carries a to-one as the related entity's own
     * response body rather than its key, so the message has no identifier
     * to publish for it. Reported as a note for the same reason as an
     * omitted collection: the mapping is legitimate.
     * </p>
     *
     * @param environment the environment the note is reported through.
     * @param metadata    the entity whose contract is written.
     * @param wire        the types the procedures convert to and from.
     * @param origin      the declaration the note is attached to.
     */
    private static void noteOmittedLinks(
        final SourceEnvironment environment, final EntityMetadata metadata, final GrpcWireShape wire,
        final SourceElement origin) {

        if (!wire.mapped()) {

            return;
        }

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (relationship == null || relationship.isCollection()) {

                continue;
            }
            environment.note(OMITS_PREFIX
                + property.fieldName()
                + "' link: over a DTO topology the response carries it as the related entity's own body, not as "
                + "an identifier. Read it through the "
                + relationship.targetSourceType().simpleName()
                + " service instead.", origin);
        }
    }
}

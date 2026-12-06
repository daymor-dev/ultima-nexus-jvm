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

import org.jspecify.annotations.Nullable;

/**
 * Which Java types a gRPC procedure converts its protobuf messages to and
 * from.
 *
 * <p>
 * The REST controller of an entity declaring a DTO topology binds the
 * generated request and response records, and maps them to the use case
 * through the generated DTO mapper. The gRPC service has to bind the very
 * same records: they are where the topology decides what a caller may
 * write and what it may read — a read-only field is absent from the
 * request record, a write-only one from the response record, and the
 * identifier is left off a create unless the client supplies it. Converting
 * the protobuf message to the persistence type instead would bypass every
 * one of those decisions.
 * </p>
 *
 * <p>
 * An entity without a DTO topology has no records, so its messages convert
 * to and from the generated entity — the {@linkplain #entity() entity shape}.
 * </p>
 *
 * {@snippet :
 *
 * GrpcWireShape wire = GrpcWireShapes.resolve(metadata, environment).orElseThrow();
 *
 * if (wire.mapped()) {
 *
 *     ClassName request = wire.request().type();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcWireRecord
 * @see    GrpcWireShapes
 * @see    GrpcServiceClassGenerator
 * @since  0.9.0
 */
public final class GrpcWireShape {

    /** The component name the identifier travels under on every wire record. */
    public static final String ID_COMPONENT = "id";

    /** The shape of an entity whose messages convert to and from the generated entity. */
    private static final GrpcWireShape ENTITY_SHAPE = new GrpcWireShape(null, null);

    /** The record a write procedure converts its payload to, or {@code null} for the entity shape. */
    private final @Nullable GrpcWireRecord requestRecord;

    /** The record a procedure converts to its response payload, or {@code null} for the entity shape. */
    private final @Nullable GrpcWireRecord responseRecord;

    private GrpcWireShape(final @Nullable GrpcWireRecord request, final @Nullable GrpcWireRecord response) {

        this.requestRecord = request;
        this.responseRecord = response;
    }

    /**
     * Returns the shape of an entity without a DTO topology.
     *
     * @return the entity shape.
     */
    public static GrpcWireShape entity() {

        return ENTITY_SHAPE;
    }

    /**
     * Returns the shape binding the given request and response records.
     *
     * <p>
     * A {@code SINGLE} topology passes the same record twice.
     * </p>
     *
     * @param  request  the record a write converts its payload to.
     * @param  response the record converted to a response payload.
     * @return          the mapped shape.
     */
    public static GrpcWireShape of(final GrpcWireRecord request, final GrpcWireRecord response) {

        return new GrpcWireShape(Objects.requireNonNull(request, "request"),
            Objects.requireNonNull(response, "response"));
    }

    /**
     * Returns whether the messages convert to and from wire records rather
     * than the generated entity.
     *
     * @return {@code true} when the entity declares a DTO topology.
     */
    public boolean mapped() {

        return requestRecord != null;
    }

    /**
     * Returns the record a write procedure converts its payload to.
     *
     * @return                       the request record.
     * @throws IllegalStateException for the entity shape.
     */
    public GrpcWireRecord request() {

        if (requestRecord == null) {

            throw new IllegalStateException("The entity shape binds no request record.");
        }
        return requestRecord;
    }

    /**
     * Returns the record a procedure converts to its response payload.
     *
     * @return                       the response record.
     * @throws IllegalStateException for the entity shape.
     */
    public GrpcWireRecord response() {

        if (responseRecord == null) {

            throw new IllegalStateException("The entity shape binds no response record.");
        }
        return responseRecord;
    }
}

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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.annotation.GrpcOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

/**
 * Renders an entity's generated {@code .proto} file.
 *
 * <p>
 * Schema-first is the only way gRPC is used in practice: the
 * {@code .proto} is the contract, and both the server stubs and every
 * client — in any language — are generated from it. Emitting it as a real
 * build artefact rather than deriving the service at runtime means the
 * contract is reviewable, diffable between versions, and directly usable
 * by a consumer who never sees the Java source.
 * </p>
 *
 * <p>
 * Each entity gets its own file declaring its messages and one service,
 * so several entities compose into one server without colliding.
 * </p>
 *
 * {@snippet :
 *
 * String proto = new GrpcProtoRenderer(metadata).render();
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcTypeMapper
 * @since  0.9.0
 */
public final class GrpcProtoRenderer {

    /** The identifier field, present on every message keyed by one. */
    static final String ID_FIELD = "id";

    /** The field carrying the entity payload inside a request or response. */
    static final String PAYLOAD_FIELD = "entity";

    /** The field reporting whether a delete removed a row. */
    static final String DELETED_FIELD = "deleted";

    /** The paging argument naming how many rows a list procedure emits. */
    static final String PAGE_SIZE_FIELD = "page_size";

    /** The batch outcome's count of rows written. */
    static final String SUCCEEDED_FIELD = "succeeded";

    /** The batch outcome's count of rows rejected. */
    static final String FAILED_FIELD = "failed";

    /** The protobuf scalar carrying a 32-bit count or size. */
    private static final String INT32 = "int32";

    /** The keyword marking one side of a procedure as streaming. */
    private static final String STREAM_KEYWORD = "stream ";

    /** Two spaces, the protobuf style guide's indent. */
    private static final String INDENT = "  ";

    /** Opens a protobuf message declaration. */
    private static final String MESSAGE_KEYWORD = "message ";

    /** Opens the body of a message or service declaration. */
    private static final String OPEN_BLOCK = " {\n";

    /** Separates a message or service body from what follows it. */
    private static final String CLOSE_BLOCK = "}\n\n";

    /** Suffix naming the identifier field of a to-one link. */
    private static final String ID_FIELD_SUFFIX = "_id";

    /** What the surface is called and which procedures it publishes. */
    private final GrpcSurface grpcSurface;

    /**
     * Creates a renderer for an entity without a DTO topology, with no
     * bulk surface.
     *
     * @param metadata the entity metadata.
     */
    public GrpcProtoRenderer(final EntityMetadata metadata) {

        this(metadata, BulkConfig.disabled());
    }

    /**
     * Creates a renderer for an entity without a DTO topology.
     *
     * @param metadata   the entity metadata.
     * @param bulkConfig the entity's resolved bulk configuration, which
     *                   decides whether the batch procedure is declared.
     */
    public GrpcProtoRenderer(final EntityMetadata metadata, final BulkConfig bulkConfig) {

        this(metadata, bulkConfig, GrpcWireShape.entity());
    }

    /**
     * Creates a renderer for the given entity.
     *
     * @param metadata   the entity metadata.
     * @param bulkConfig the entity's resolved bulk configuration, which
     *                   decides whether the batch procedure is declared.
     * @param wire       the types the procedures convert their messages to
     *                   and from, which decide the fields the entity
     *                   message publishes.
     */
    public GrpcProtoRenderer(final EntityMetadata metadata, final BulkConfig bulkConfig, final GrpcWireShape wire) {

        this.grpcSurface = new GrpcSurface(Objects.requireNonNull(metadata, "metadata"), bulkConfig, wire);
    }

    /**
     * Renders the {@code .proto} file.
     *
     * @return the protobuf source text.
     */
    public String render() {

        final StringBuilder proto = new StringBuilder(512);
        appendHeader(proto);
        appendEntityMessage(proto);
        appendOperationMessages(proto);
        appendService(proto);
        return proto.toString();
    }

    /**
     * Returns what the surface is called and which procedures it
     * publishes.
     *
     * @return the surface description.
     */
    public GrpcSurface surface() {

        return grpcSurface;
    }

    private void appendHeader(final StringBuilder proto) {

        proto.append("syntax = \"proto3\";\n\npackage ")
            .append(grpcSurface.protoPackage())
            .append(";\n\noption java_multiple_files = true;\noption java_package = \"")
            .append(GrpcNames.javaPackage(grpcSurface))
            .append("\";\noption java_outer_classname = \"")
            .append(grpcSurface.messageName())
            .append("Proto\";\n\n");
    }

    /**
     * Appends the message carrying the entity's state.
     *
     * <p>
     * Field numbers are assigned in declaration order starting at one and
     * never reused, which is what makes the wire format stable: a
     * consumer compiled against an earlier version keeps reading the
     * fields it knows.
     * </p>
     *
     * @param proto the buffer being built.
     */
    private void appendEntityMessage(final StringBuilder proto) {

        proto.append(MESSAGE_KEYWORD).append(grpcSurface.messageName()).append(OPEN_BLOCK);
        int number = 1;
        proto.append(field(GrpcTypeMapper.DEFAULT_TYPE, ID_FIELD, number));
        number++;

        for (final PropertyDescriptor property: grpcSurface.scalarProperties()) {

            proto.append(field(GrpcTypeMapper.protoTypeOf(property.type()), snakeCase(property.fieldName()), number));
            number++;
        }

        for (final PropertyDescriptor property: grpcSurface.linkedRelationships()) {

            proto.append(field(GrpcTypeMapper.DEFAULT_TYPE, snakeCase(property.fieldName()) + ID_FIELD_SUFFIX, number));
            number++;
        }
        proto.append(CLOSE_BLOCK);
    }

    private void appendOperationMessages(final StringBuilder proto) {

        for (final GrpcOperation operation: GrpcOperation.values()) {

            if (grpcSurface.carries(operation)) {

                appendRequest(proto, operation);
                appendResponse(proto, operation);
            }
        }
    }

    private void appendRequest(final StringBuilder proto, final GrpcOperation operation) {

        proto.append(MESSAGE_KEYWORD).append(grpcSurface.requestMessage(operation)).append(OPEN_BLOCK);

        switch (operation) {

            case FIND_BY_ID, DELETE_BY_ID -> proto.append(field(GrpcTypeMapper.DEFAULT_TYPE, ID_FIELD, 1));
            case FIND_BY_BUSINESS_KEY -> appendKeyFields(proto);
            case FIND_ALL -> proto.append(field(INT32, PAGE_SIZE_FIELD, 1));
            case SAVE, SAVE_ALL -> proto.append(field(grpcSurface.messageName(), PAYLOAD_FIELD, 1));
            default -> proto.append(field(GrpcTypeMapper.DEFAULT_TYPE, ID_FIELD, 1))
                .append(field(grpcSurface.messageName(), PAYLOAD_FIELD, 2));
        }
        proto.append(CLOSE_BLOCK);
    }

    // One field per key property, typed like the property, so a client sets the key as it reads it on the entity.
    private void appendKeyFields(final StringBuilder proto) {

        int number = 1;

        for (final PropertyDescriptor property: grpcSurface.businessKeyProperties()) {

            proto.append(field(GrpcTypeMapper.protoTypeOf(property.type()), snakeCase(property.fieldName()), number));
            number++;
        }
    }

    /**
     * Appends a procedure's response message.
     *
     * <p>
     * Every response wraps its result in a message of its own rather than
     * returning the entity directly. That is what lets a later version add
     * a field — a total count, a warning — without changing the procedure
     * signature and breaking every generated client.
     * </p>
     *
     * @param proto     the buffer being built.
     * @param operation the published operation.
     */
    private void appendResponse(final StringBuilder proto, final GrpcOperation operation) {

        proto.append(MESSAGE_KEYWORD).append(grpcSurface.responseMessage(operation)).append(OPEN_BLOCK);

        if (operation == GrpcOperation.DELETE_BY_ID) {

            proto.append(field("bool", DELETED_FIELD, 1));
        } else if (operation == GrpcOperation.SAVE_ALL) {

            // The batch answers with counts rather than the rows: echoing every written entity back
            // would double the payload of an upload whose point was to avoid one large message.
            proto.append(field(INT32, SUCCEEDED_FIELD, 1)).append(field(INT32, FAILED_FIELD, 2));
        } else {

            proto.append(field(grpcSurface.messageName(), PAYLOAD_FIELD, 1));
        }
        proto.append(CLOSE_BLOCK);
    }

    /**
     * Appends the service declaring one {@code rpc} per published
     * operation.
     *
     * <p>
     * The collection read is declared {@code stream} on the response
     * side: the server emits one message per row as it is produced, so
     * neither side has to hold the whole page in memory, and a reactive
     * implementation maps onto it without an impedance mismatch.
     * </p>
     *
     * @param proto the buffer being built.
     */
    private void appendService(final StringBuilder proto) {

        proto.append("service ").append(grpcSurface.serviceName()).append(OPEN_BLOCK);

        for (final GrpcOperation operation: GrpcOperation.values()) {

            if (!grpcSurface.carries(operation)) {

                continue;
            }
            proto.append(INDENT).append("rpc ").append(grpcSurface.procedureName(operation)).append(" (");

            if (acceptsStream(operation)) {

                proto.append(STREAM_KEYWORD);
            }
            proto.append(grpcSurface.requestMessage(operation)).append(") returns (");

            if (streams(operation)) {

                proto.append(STREAM_KEYWORD);
            }
            proto.append(grpcSurface.responseMessage(operation)).append(") {}\n");
        }
        proto.append("}\n");
    }

    /**
     * Returns whether the operation is published as a server-streaming
     * procedure.
     *
     * @param  operation the published operation.
     * @return           {@code true} when the response side streams.
     */
    static boolean streams(final GrpcOperation operation) {

        return operation == GrpcOperation.FIND_ALL;
    }

    /**
     * Returns whether the operation is published as a client-streaming
     * procedure.
     *
     * @param  operation the published operation.
     * @return           {@code true} when the request side streams.
     */
    static boolean acceptsStream(final GrpcOperation operation) {

        return operation == GrpcOperation.SAVE_ALL;
    }

    private static String field(final String type, final String name, final int number) {

        return INDENT + type + ' ' + name + " = " + number + ";\n";
    }

    /**
     * Converts a Java field name to the {@code lower_snake_case} protobuf
     * style guide expects.
     *
     * <p>
     * The generated Java accessors come back out as camel case, so this
     * only affects how the field reads on the wire and in a client
     * generated for another language.
     * </p>
     *
     * @param  fieldName the Java field name.
     * @return           the protobuf field name.
     */
    static String snakeCase(final String fieldName) {

        final StringBuilder converted = new StringBuilder(fieldName.length() + 4);

        for (int index = 0; index < fieldName.length(); index++) {

            final char character = fieldName.charAt(index);

            if (Character.isUpperCase(character)) {

                if (index > 0) {

                    converted.append('_');
                }
                converted.append(Character.toLowerCase(character));
            } else {

                converted.append(character);
            }
        }
        return converted.toString();
    }

    /**
     * Returns the operations the surface publishes, in declaration order.
     *
     * @return the published operations.
     */
    public List<GrpcOperation> publishedOperations() {

        final List<GrpcOperation> published = new ArrayList<>();

        for (final GrpcOperation operation: GrpcOperation.values()) {

            if (grpcSurface.carries(operation)) {

                published.add(operation);
            }
        }
        return published;
    }
}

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
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.GrpcOperation;
import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.GrpcDirective;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

/**
 * What an entity's gRPC surface is called and which procedures it
 * publishes.
 *
 * <p>
 * The {@code .proto} and the service implementation have to agree on
 * every name and on every decision about whether a procedure exists.
 * Answering both questions in one place is what guarantees they cannot
 * drift: the renderer writes an {@code rpc} only when this says it is
 * published, and the generator emits the matching method override from
 * the same answer.
 * </p>
 *
 * {@snippet :
 *
 * GrpcWireShape wire = GrpcWireShapes.resolve(metadata, environment).orElseThrow();
 *
 * GrpcSurface surface = new GrpcSurface(metadata, bulkConfig, wire);
 *
 * String service = surface.serviceName();
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcProtoRenderer
 * @since  0.9.0
 */
public final class GrpcSurface {

    /** The message suffix naming a procedure's request. */
    private static final String REQUEST_SUFFIX = "Request";

    /** The message suffix naming a procedure's response. */
    private static final String RESPONSE_SUFFIX = "Response";

    /** The entity whose surface this describes. */
    private final EntityMetadata entity;

    /** The entity's bulk surface, gating the batch procedure. */
    private final BulkConfig bulk;

    /** The types the procedures convert their messages to and from. */
    private final GrpcWireShape wireShape;

    /**
     * Creates a surface description for an entity without a DTO topology,
     * with no bulk surface.
     *
     * @param metadata the entity metadata.
     */
    public GrpcSurface(final EntityMetadata metadata) {

        this(metadata, BulkConfig.disabled());
    }

    /**
     * Creates a surface description for an entity without a DTO topology.
     *
     * @param metadata   the entity metadata.
     * @param bulkConfig the entity's resolved bulk configuration, which
     *                   decides whether the batch procedure is published.
     */
    public GrpcSurface(final EntityMetadata metadata, final BulkConfig bulkConfig) {

        this(metadata, bulkConfig, GrpcWireShape.entity());
    }

    /**
     * Creates a surface description for the given entity.
     *
     * @param  metadata                 the entity metadata.
     * @param  bulkConfig               the entity's resolved bulk
     *                                  configuration, which decides whether
     *                                  the batch procedure is published.
     * @param  wire                     the types the procedures convert
     *                                  their messages to and from.
     * @throws IllegalArgumentException when the wire shape contradicts the
     *                                  entity's DTO topology.
     */
    public GrpcSurface(final EntityMetadata metadata, final BulkConfig bulkConfig, final GrpcWireShape wire) {

        this.entity = Objects.requireNonNull(metadata, "metadata");
        this.bulk = Objects.requireNonNull(bulkConfig, "bulkConfig");
        this.wireShape = Objects.requireNonNull(wire, "wire");

        // A mismatch would silently publish the persistence type where REST publishes the wire records, or
        // the reverse — exactly the drift the wire shape exists to prevent.
        if (wire.mapped() == metadata.naming().dtoTypology().isSame()) {

            throw new IllegalArgumentException(
                "The gRPC wire shape of " + metadata.entitySimpleName() + " does not match its DTO topology.");
        }
    }

    /**
     * Returns the gRPC service name the entity is published under.
     *
     * @return the service name.
     */
    public String serviceName() {

        final GrpcDirective directive = entity.adapterPlan().grpcDirective();

        if (directive == null) {

            return entity.entitySimpleName() + "Service";
        }
        return directive.resolvedServiceName(entity.entitySimpleName());
    }

    /**
     * Returns the protobuf package the generated {@code .proto} declares.
     *
     * @return the protobuf package.
     */
    public String protoPackage() {

        // Named after the user's own type, not the generated entity: a DTO topology may place the entity in a
        // sub-package, and the contract a client compiles against must not move with that choice.
        final String sourcePackage = entity.sourceTypeName().packageName();
        final GrpcDirective directive = entity.adapterPlan().grpcDirective();

        if (directive == null) {

            return sourcePackage;
        }
        return directive.resolvedProtoPackage(sourcePackage);
    }

    /**
     * Returns the protobuf message name carrying the entity's state.
     *
     * @return the message name.
     */
    public String messageName() {

        return entity.entitySimpleName();
    }

    /**
     * Returns the name of the {@code rpc} publishing the given operation.
     *
     * @param  operation the published operation.
     * @return           the procedure name.
     */
    public String procedureName(final GrpcOperation operation) {

        return switch (operation) {

            case FIND_BY_ID -> "Get" + messageName();
            case FIND_BY_BUSINESS_KEY -> "Get" + messageName() + "ByBusinessKey";
            case FIND_ALL -> "List" + messageName() + 's';
            case SAVE -> "Create" + messageName();
            case UPDATE_BY_ID -> "Update" + messageName();
            case DELETE_BY_ID -> "Delete" + messageName();
            case SAVE_ALL -> "Import" + messageName() + 's';
        };
    }

    /**
     * Returns the request message name of the given operation.
     *
     * @param  operation the published operation.
     * @return           the request message name.
     */
    public String requestMessage(final GrpcOperation operation) {

        return procedureName(operation) + REQUEST_SUFFIX;
    }

    /**
     * Returns the response message name of the given operation.
     *
     * @param  operation the published operation.
     * @return           the response message name.
     */
    public String responseMessage(final GrpcOperation operation) {

        return procedureName(operation) + RESPONSE_SUFFIX;
    }

    /**
     * Returns whether the gRPC surface carries the given operation.
     *
     * <p>
     * Both gates must pass: the core has to enable the operation at all,
     * and the annotation's scope has to include it.
     * </p>
     *
     * @param  operation the gRPC operation.
     * @return           {@code true} when the procedure is published.
     */
    public boolean carries(final GrpcOperation operation) {

        return coreEnables(operation) && entity.adapterPlan().carriesGrpcOperation(operation);
    }

    /**
     * Returns the properties the business key is made of, in key order.
     *
     * <p>
     * They are the fields of the lookup's request and are decoded back into the key the use case takes, so each one
     * carries the property's own type and enum-ness.
     * </p>
     *
     * @return                       the key properties; empty for an entity that declares no business key.
     * @throws IllegalStateException when a key component names a property the entity does not declare.
     */
    public List<PropertyDescriptor> businessKeyProperties() {

        final List<PropertyDescriptor> keyProperties = new ArrayList<>();

        for (final BusinessKeyField.Component component: entity.businessKey().components()) {

            keyProperties.add(entity.properties()
                .stream()
                .filter(property -> property.fieldName().equals(component.fieldName()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("The business key of "
                    + entity.entitySimpleName()
                    + " names the property "
                    + component.fieldName()
                    + ", which the entity does not declare")));
        }
        return keyProperties;
    }

    /**
     * Returns the entity the surface describes.
     *
     * @return the entity metadata.
     */
    public EntityMetadata metadata() {

        return entity;
    }

    /**
     * Returns whether the procedures drive a reactive use case.
     *
     * <p>
     * A reactive service answers with a publisher rather than a value, so
     * the procedure hands that publisher to the pump instead of writing a
     * result inline. The wire contract is identical either way — the same
     * {@code .proto} serves both — so this changes only how the body is
     * emitted.
     * </p>
     *
     * @return {@code true} when the entity's stack is reactive.
     */
    public boolean isReactive() {

        return entity.adapterPlan().isReactive();
    }

    /**
     * Returns the properties published as fields of the entity message.
     *
     * <p>
     * Relationships are excluded: protobuf has no lazy reference, so
     * embedding a related message would either force the whole object
     * graph onto every response or publish a field that is always empty.
     * The link travels as the related entity's identifier instead.
     * </p>
     *
     * <p>
     * Over a DTO topology the message carries what the wire records carry
     * — every component of the response record, then each write-only one
     * the request record adds — so a field the topology keeps off both
     * records is never published.
     * </p>
     *
     * @return the scalar properties, in field-number order.
     */
    public List<PropertyDescriptor> scalarProperties() {

        final List<PropertyDescriptor> candidates;

        if (wireShape.mapped()) {

            candidates = new ArrayList<>(wireShape.response().components());
            candidates.addAll(wireShape.request().components());
        } else {

            candidates = entity.properties();
        }
        final List<PropertyDescriptor> scalars = new ArrayList<>();
        final Set<String> seen = new HashSet<>();

        for (final PropertyDescriptor property: candidates) {

            if (!property.isRelationship()
                && !GrpcWireShape.ID_COMPONENT.equals(property.fieldName())
                && seen.add(property.fieldName())) {

                scalars.add(property);
            }
        }
        return scalars;
    }

    /**
     * Returns the to-one relationships published as identifier fields.
     *
     * <p>
     * A collection is left out: it is owned by the other side, which
     * carries this entity's key, so publishing it here would duplicate
     * the same association in two places and leave the two able to
     * disagree.
     * </p>
     *
     * <p>
     * None is published over a DTO topology: its response record carries a
     * to-one as the related entity's own response body, not as a key, so
     * there is no identifier to read and the field would always be empty.
     * </p>
     *
     * @return the to-one relationship properties.
     */
    public List<PropertyDescriptor> linkedRelationships() {

        final List<PropertyDescriptor> links = new ArrayList<>();

        if (wireShape.mapped()) {

            return links;
        }

        for (final PropertyDescriptor property: entity.properties()) {

            if (property.isRelationship() && !Objects.requireNonNull(property.relationship()).isCollection()) {

                links.add(property);
            }
        }
        return links;
    }

    /**
     * Returns the types the procedures convert their messages to and from.
     *
     * @return the wire shape.
     */
    public GrpcWireShape wire() {

        return wireShape;
    }

    /**
     * Returns the model type the use-case service consumes and returns.
     *
     * <p>
     * The reactive stack carries the generated entity through every layer
     * whatever its topology; the blocking stack over a DTO topology works on
     * the topology's domain model.
     * </p>
     *
     * @return the use-case model type.
     */
    public ClassName useCaseType() {

        if (entity.adapterPlan().carriesGeneratedEntityEndToEnd()) {

            return entity.entityTypeName();
        }
        return entity.naming().dtoTypology().domainTypeOr(entity.entityTypeName());
    }

    private boolean coreEnables(final GrpcOperation operation) {

        final CrudOperationSet operations = entity.operations();

        return switch (operation) {

            case FIND_BY_ID -> operations.hasFindById();
            case FIND_BY_BUSINESS_KEY -> entity.hasBusinessKey();
            case FIND_ALL -> operations.hasFindAll();
            case SAVE -> operations.exposesSave();
            case UPDATE_BY_ID -> operations.hasUpdateById();
            case DELETE_BY_ID -> operations.hasDeleteById();
            case SAVE_ALL -> bulk.operations().contains(BulkOperation.SAVE_ALL);
        };
    }
}

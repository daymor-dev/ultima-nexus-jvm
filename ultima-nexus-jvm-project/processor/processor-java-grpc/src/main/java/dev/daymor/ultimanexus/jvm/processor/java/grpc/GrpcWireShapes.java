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
import java.util.Optional;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.DtoTarget;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoMembership;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.DtoFieldOverrideResolver;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.DtoMembershipResolver;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves an entity's {@link GrpcWireShape} from its DTO topology.
 *
 * <p>
 * Each record's components are resolved exactly as the record generator
 * resolves them — the same membership rules over the same properties, the
 * same {@code @DtoField} overrides read from the source declaration — so
 * the gRPC service and the REST controller cannot come to bind records of
 * different shapes. A user-supplied record is read from its own
 * declaration instead.
 * </p>
 *
 * {@snippet :
 *
 * GrpcWireShape wire = GrpcWireShapes.required(metadata, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcWireShape
 * @since  0.9.0
 */
public final class GrpcWireShapes {

    private GrpcWireShapes() {

        // Not instantiable
    }

    /**
     * Resolves the shape the entity's DTO topology implies.
     *
     * <p>
     * Empty when the shape cannot be established: the source declaration
     * cannot be found, or a user-supplied wire class is not a record the
     * service could build and read. {@link GrpcExposurePrecondition}
     * reports the latter as a compilation error.
     * </p>
     *
     * @param  metadata    the entity metadata.
     * @param  environment the host compiler services, or {@code null} when
     *                     none are available.
     * @return             the shape, or empty when it cannot be resolved.
     */
    public static
        Optional<GrpcWireShape> resolve(final EntityMetadata metadata, final @Nullable SourceEnvironment environment) {

        final DtoTypology typology = metadata.naming().dtoTypology();

        if (typology.isSame() || typology.types() == null) {

            return Optional.of(GrpcWireShape.entity());
        }
        return Optional.ofNullable(environment)
            .flatMap(env -> env.findType(metadata.sourceTypeName().canonicalName())
                .flatMap(source -> resolveMapped(metadata, source, env)));
    }

    /**
     * Resolves the shape the service generator is built with.
     *
     * <p>
     * An entity publishing no gRPC service is given the entity shape
     * without resolving anything: no generator reads it.
     * </p>
     *
     * @param  metadata              the entity metadata.
     * @param  environment           the host compiler services, or
     *                               {@code null} when none are available.
     * @return                       the resolved shape.
     * @throws IllegalStateException when the entity publishes a gRPC
     *                               service whose shape cannot be resolved —
     *                               a case the exposure precondition refuses
     *                               before generation.
     */
    public static GrpcWireShape required(final EntityMetadata metadata, final @Nullable SourceEnvironment environment) {

        if (!metadata.adapterPlan().hasGrpcInput()) {

            return GrpcWireShape.entity();
        }
        return resolve(metadata, environment).orElseThrow(() -> new IllegalStateException(
            "The gRPC wire records of " + metadata.entitySimpleName() + " cannot be resolved."));
    }

    /**
     * Returns the user-supplied wire classes the service cannot bind.
     *
     * <p>
     * The service builds a request record through its canonical constructor
     * and reads a response record through its component accessors, so a
     * supplied class has to be a record that the compilation can see.
     * </p>
     *
     * @param  metadata    the entity metadata.
     * @param  environment the host compiler services.
     * @return             the qualified names of the unusable classes, in
     *                     declaration order; empty when every class is
     *                     usable.
     */
    public static List<String> unsupportedClasses(final EntityMetadata metadata, final SourceEnvironment environment) {

        final List<String> unsupported = new ArrayList<>();

        for (final ClassName supplied: suppliedClasses(metadata)) {

            if (findRecord(supplied, environment).isEmpty()) {

                unsupported.add(supplied.canonicalName());
            }
        }
        return List.copyOf(unsupported);
    }

    private static Optional<GrpcWireShape> resolveMapped(
        final EntityMetadata metadata, final SourceType source, final SourceEnvironment environment) {

        final DtoTypology.DtoTypes types = Objects.requireNonNull(metadata.naming().dtoTypology().types());
        final DtoConfig config = metadata.dtoContext().dtoConfig();
        final DtoMembership membership = membership(metadata, source);
        final ClassName single = types.dto();

        if (single != null) {

            return wireRecord(metadata, new Target(single, config.dtoClass(), DtoTarget.SINGLE), membership,
                environment).map(unified -> GrpcWireShape.of(unified, unified));
        }
        final Optional<GrpcWireRecord> request = wireRecord(metadata,
            new Target(Objects.requireNonNull(types.request()), config.requestClass(), DtoTarget.REQUEST), membership,
            environment);
        final Optional<GrpcWireRecord> response = wireRecord(metadata,
            new Target(Objects.requireNonNull(types.response()), config.responseClass(), DtoTarget.RESPONSE),
            membership, environment);
        return request.flatMap(in -> response.map(out -> GrpcWireShape.of(in, out)));
    }

    private static Optional<GrpcWireRecord> wireRecord(
        final EntityMetadata metadata, final Target target, final DtoMembership membership,
        final SourceEnvironment environment) {

        if (!target.supplied().isEmpty()) {

            return findRecord(target.type(), environment)
                .map(declaration -> new GrpcWireRecord(target.type(), suppliedComponents(metadata, declaration)));
        }
        final List<PropertyDescriptor> components = new ArrayList<>();

        for (final PropertyDescriptor property: propertiesWithId(metadata)) {

            if (membership.includesIn(property.fieldName(), target.target())) {

                components.add(property);
            }
        }
        return Optional.of(new GrpcWireRecord(target.type(), components));
    }

    /**
     * Resolves which record each property belongs to, exactly as the
     * record generator does.
     *
     * @param  metadata the entity metadata.
     * @param  source   the entity's source declaration, carrying any
     *                  {@code @DtoField} overrides.
     * @return          the membership of every property, the id included.
     */
    private static DtoMembership membership(final EntityMetadata metadata, final SourceType source) {

        final DtoMembershipResolver.IdAllocation allocation;

        if (metadata.idBridge() == null) {

            allocation = DtoMembershipResolver.IdAllocation.SERVER_ALLOCATED;
        } else {

            allocation = DtoMembershipResolver.IdAllocation.CLIENT_SUPPLIED;
        }
        return DtoMembershipResolver.resolve(propertiesWithId(metadata), GrpcWireShape.ID_COMPONENT, Set.of(),
            DtoFieldOverrideResolver.resolve(source), metadata.dtoContext().dtoConfig(), allocation,
            DtoMembershipResolver.Reporting.none());
    }

    private static List<PropertyDescriptor> propertiesWithId(final EntityMetadata metadata) {

        final List<PropertyDescriptor> withId = new ArrayList<>(metadata.properties().size() + 1);
        withId.add(new PropertyDescriptor(GrpcWireShape.ID_COMPONENT, metadata.boxedIdType(), List.of(), false, false,
            false, null));
        withId.addAll(metadata.properties());
        return withId;
    }

    // A supplied component keeps its own declared type — that is what its constructor takes — and borrows the
    // relationship of the entity property it names, so a to-one link is recognised and never read off the message.
    private static
        List<PropertyDescriptor> suppliedComponents(final EntityMetadata metadata, final SourceType declared) {

        final List<PropertyDescriptor> components = new ArrayList<>();

        for (final SourceProperty component: declared.properties()) {

            final boolean isEnum = component.type()
                .declaration()
                .map(componentType -> componentType.shape() == SourceShape.ENUM)
                .orElse(false);
            components.add(new PropertyDescriptor(component.simpleName(), component.type().typeName(), List.of(),
                isEnum, false, false, relationshipOf(metadata, component.simpleName())));
        }
        return components;
    }

    private static @Nullable RelationshipDescriptor relationshipOf(final EntityMetadata metadata, final String name) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.fieldName().equals(name)) {

                return property.relationship();
            }
        }
        return null;
    }

    private static List<ClassName> suppliedClasses(final EntityMetadata metadata) {

        final DtoTypology.DtoTypes types = metadata.naming().dtoTypology().types();
        final DtoConfig config = metadata.dtoContext().dtoConfig();
        final List<ClassName> supplied = new ArrayList<>();

        if (types == null) {

            return supplied;
        }
        addIfSupplied(supplied, types.dto(), config.dtoClass());
        addIfSupplied(supplied, types.request(), config.requestClass());
        addIfSupplied(supplied, types.response(), config.responseClass());
        return supplied;
    }

    private static
        void addIfSupplied(final List<ClassName> supplied, final @Nullable ClassName type, final String declared) {

        if (type != null && !declared.isEmpty()) {

            supplied.add(type);
        }
    }

    private static Optional<SourceType> findRecord(final ClassName type, final SourceEnvironment environment) {

        return environment.findType(type.canonicalName()).filter(found -> found.shape() == SourceShape.RECORD);
    }

    /**
     * One record the topology names.
     *
     * @param type     the record type.
     * @param supplied the user-supplied class name, or empty when the
     *                 framework generates the record.
     * @param target   the DTO target the record serves.
     */
    private record Target(ClassName type, String supplied, DtoTarget target) {}
}

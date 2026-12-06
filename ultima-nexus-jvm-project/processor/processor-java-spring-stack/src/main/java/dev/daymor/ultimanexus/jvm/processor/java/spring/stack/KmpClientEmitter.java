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

import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.DtoMembership;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.ClientDirective;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Writes an entity's multiplatform client, when the build asked for one.
 *
 * <p>
 * The multiplatform client cannot travel with the rest of the generated
 * stack. Every other artefact is a {@code JavaFile} the host compilation
 * goes on to compile; a Kotlin file for Android and iOS is compiled by a
 * different toolchain entirely, so it is written to the multiplatform
 * module's source tree through {@link KmpOutput} rather than through the
 * filer. This emitter is the seam where that difference is handled, so the
 * rest of the stack keeps its single {@code List<JavaFile>} shape.
 * </p>
 *
 * <p>
 * Emission is opt-in twice over: the entity must carry a client directive,
 * and the build must have named a destination. A build that has not opted
 * in pays nothing and sees no change.
 * </p>
 *
 * {@snippet :
 * KmpClientEmitter.emit(metadata, directive, queryConfig, projectionConfig, capabilities, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    KmpClientGenerator
 * @since  0.9.0
 */
final class KmpClientEmitter {

    private KmpClientEmitter() {

        // Not instantiable
    }

    /**
     * Writes the entity's multiplatform client when the build opted in.
     *
     * @param metadata         the entity the client is generated for.
     * @param directive        the entity's client directive, or {@code null}
     *                         when it declares no client.
     * @param queryConfig      the resolved query configuration.
     * @param projectionConfig the resolved projection configuration.
     * @param capabilities     the capabilities contributing operations.
     * @param environment      the host compiler services, or {@code null}
     *                         when unavailable.
     */
    static void emit(
        final EntityMetadata metadata, final @Nullable ClientDirective directive, final QueryConfig queryConfig,
        final ProjectionConfig projectionConfig, final ClientCapabilities capabilities,
        final @Nullable SourceEnvironment environment) {

        if (directive == null || environment == null) {

            return;
        }
        final KmpOutput output = KmpOutput.forOptions(environment.options());

        if (!output.isActive()) {

            return;
        }
        // The bodies travel with the client because it is typed against them and the JVM DTOs
        // cannot serve: they are Java in a module the multiplatform compiler never sees, carrying
        // Jakarta and Swagger annotations that do not exist off the JVM.
        //
        // Membership is resolved from the same plan the server records use, so the Kotlin record is
        // a projection of the Java one. Without the source type the resolver cannot report an
        // override conflict against a element, and generating a body that silently disagrees with
        // the server is worse than generating none, so emission is skipped.
        final Optional<SourceType> sourceType = environment.findType(metadata.sourceTypeName().canonicalName());

        if (sourceType.isEmpty()) {

            return;
        }
        final DtoMembership membership = DtoMembershipPlan.resolve(DtoMembershipPlan.propertiesWithId(metadata),
            metadata.dtoContext().dtoConfig(), metadata.idBridge(), sourceType.get(), environment);
        final KmpDtoGenerator dto = new KmpDtoGenerator(metadata, membership);
        output.write(dto.packageName(), dto.fileName(), dto.generate());
        emitProjections(metadata, projectionConfig, environment, output);
        // The enum peers travel for the same reason the bodies do: the DTOs and screens name the
        // entity's enums by their Java qualified names, which resolve nowhere off the JVM.
        new KmpEnumGenerator(metadata, environment).emitInto(output);

        if (OwnershipPreviewGenerator.served(metadata)) {

            final KmpPreviewGenerator preview = new KmpPreviewGenerator(metadata);
            output.write(preview.packageName(), preview.fileName(), preview.generate());
        }
        KmpClientGenerator generator = new KmpClientGenerator(metadata, directive.service(), directive.basePath(),
            queryConfig, projectionConfig, capabilities);

        if (directive.pages()) {

            generator = generator.withPageMethods();
        }

        output.write(generator.packageName(), generator.fileName(), generator.generate());
        KmpAggregationGenerator.of(metadata, queryConfig)
            .ifPresent(
                vocabulary -> output.write(vocabulary.packageName(), vocabulary.fileName(), vocabulary.generate()));
    }

    // The client decodes a projection endpoint into the projection type, a Java record of the server module, so the
    // peer travels under the same qualified name.
    private static void emitProjections(
        final EntityMetadata metadata, final ProjectionConfig projectionConfig, final SourceEnvironment environment,
        final KmpOutput output) {

        if (!projectionConfig.enabled()) {

            return;
        }

        for (final ProjectionDescriptor descriptor: projectionConfig.projections()) {

            environment.findType(descriptor.projectionType().canonicalName())
                .ifPresent(projection -> emitProjection(metadata, descriptor, projection, output));
        }
    }

    private static void emitProjection(
        final EntityMetadata metadata, final ProjectionDescriptor descriptor, final SourceType projection,
        final KmpOutput output) {

        final List<KmpProjectionGenerator.Component> components = projection.properties()
            .stream()
            .map(component -> new KmpProjectionGenerator.Component(component.simpleName(), component.type().typeName()))
            .toList();
        final KmpProjectionGenerator peer = new KmpProjectionGenerator(metadata, descriptor, components);
        output.write(peer.packageName(), peer.fileName(), peer.generate());
    }
}

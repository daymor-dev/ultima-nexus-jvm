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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Writes the {@code {Entity}EntitySecurityContribution} bean for a
 * {@code @Secured} entity.
 *
 * <p>
 * The contribution carries the entity's HTTP base path + role matrix
 * to the framework's security filter chain, which installs one
 * {@code requestMatchers(verb, basePath/**)} authorisation rule per
 * HTTP verb. It is independent of DTO generation: a {@code @Secured}
 * entity must contribute its authorisation rules regardless of its
 * request-DTO topology (SAME, SINGLE or SPLIT). It is therefore
 * written here — not alongside the DTO artefacts, whose writer
 * legitimately no-ops for a same-typology entity.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    EntitySecurityContributionGenerator
 * @since  0.9.0
 */
final class SecurityContributionWriter {

    /** The {@code @Generated} processor name stamped on the bean. */
    private final String processorName;

    /**
     * Creates a writer stamping the given processor name.
     *
     * @param processorName the {@code @Generated} value
     */
    SecurityContributionWriter(final String processorName) {

        this.processorName = processorName;
    }

    /**
     * Writes the contribution bean when the entity is
     * {@code @Secured}; a no-op otherwise.
     *
     * @param environment the environment the bean is written through
     * @param metadata    the entity metadata
     * @param origin      the declaration the bean was generated from
     */
    void write(final SourceEnvironment environment, final EntityMetadata metadata, final SourceElement origin) {

        writeOwnership(environment, metadata, origin);
        final SecurityConfig security = metadata.dtoContext().securityConfig();

        if (!security.enabled()) {

            return;
        }
        environment.output()
            .write(EntitySecurityContributionGenerator.generate(metadata.packageName(), metadata.entitySimpleName(),
                metadata.restPath(), security, processorName), origin);
        writeOwnedLinks(environment, metadata, security, origin);
    }

    // A link to an owned type is guarded by that type's write roles, not the owner's; without its own rule
    // the owner's path rule would cover it, and a caller could never link a row that is theirs to use.
    private void writeOwnedLinks(
        final SourceEnvironment environment, final EntityMetadata metadata, final SecurityConfig security,
        final SourceElement origin) {

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (relationship == null || !relationship.link() || !relationship.targetAccess().owned()) {

                continue;
            }
            final String target = relationship.targetSourceType().simpleName();
            environment.output()
                .write(EntitySecurityContributionGenerator.generateLink(metadata.packageName(),
                    metadata.entitySimpleName() + target + "LinkSecurityContribution",
                    metadata.entitySimpleName() + '.' + property.fieldName(),
                    metadata.restPath() + "/*" + relationship.targetRestPath(), security.roleMatrix(),
                    relationship.targetAccess().writeRoles(), processorName), origin);
        }
    }

    /**
     * Writes the ownership contribution when the entity is {@code @OwnedBy}; a
     * no-op otherwise.
     *
     * <p>
     * Independent of the role matrix: an entity may narrow its rows to their
     * owner without naming a role, so this must not be gated on
     * {@code @Secured} being present.
     * </p>
     *
     * @param environment the environment the bean is written through.
     * @param metadata    the entity metadata.
     * @param origin      the declaration the bean was generated from.
     */
    private void writeOwnership(
        final SourceEnvironment environment, final EntityMetadata metadata, final SourceElement origin) {

        final OwnershipConfig ownership = metadata.ownership();

        if (!ownership.enabled()) {

            return;
        }
        final List<ReadGrantResolver.Resolved> grants
            = ReadGrantResolver.resolve(metadata, origin, environment).orElse(List.of());

        environment.output()
            .write(EntityOwnershipContributionGenerator.generate(metadata.packageName(), metadata.entitySimpleName(),
                ownership, parentNameOf(metadata), processorName, metadata.partyColumn(), grants), origin);
        GrantLookupGenerator.generate(metadata, grants, processorName)
            .ifPresent(file -> environment.output().write(file, origin));
        writePreview(environment, metadata, ownership, !grants.isEmpty(), origin);
    }

    // A preview is served over REST only: it is a read surface of its own beside the entity's endpoints.
    private void writePreview(
        final SourceEnvironment environment, final EntityMetadata metadata, final OwnershipConfig ownership,
        final boolean grantsResolved, final SourceElement origin) {

        if (!grantsResolved || !OwnershipPreviewGenerator.served(metadata)) {

            return;
        }
        final boolean reactive = metadata.adapterPlan().hasReactiveRestInput();

        environment.output()
            .writeSource(OwnershipPreviewGenerator.previewType(metadata).canonicalName(),
                OwnershipPreviewGenerator.renderRecord(metadata, ownership.previewFields(), processorName), origin);
        environment.output()
            .write(OwnershipPreviewGenerator.controller(metadata, ownership.previewFields(), reactive, processorName),
                origin);
    }

    private static String parentNameOf(final EntityMetadata metadata) {

        return metadata.ownerParentReference()
            .map(reference -> reference.relationship().targetAccess().entityName())
            .orElse("");
    }
}

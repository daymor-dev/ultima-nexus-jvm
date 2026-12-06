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
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.DtoTarget;
import dev.daymor.ultimanexus.jvm.processor.common.DtoFieldOverride;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.DtoFieldOverrideResolver;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.DtoMembershipResolver;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceDtoConfigReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the field names present in a generated DTO record for a
 * split-topology entity.
 *
 * <p>
 * The generated {@code {Entity}PatchApplier} reads its
 * {@code MERGE_DTO} values from the {@code *PatchRequest} record;
 * read-only and server-allocated fields excluded from that record
 * have no accessor to read from, so the applier must skip them. The
 * generated sub-resource controller has the mirror-image need: to
 * rebuild a {@code *Request} record with the parent reference
 * substituted, it must name every component in declaration order,
 * because a record offers no builder to copy through.
 * </p>
 *
 * <p>
 * Both are the same question — which fields does this DTO record
 * carry — asked of a different {@link DtoTarget}, so both are
 * answered here rather than by two resolvers that could disagree.
 * </p>
 *
 * {@snippet :
 *
 * Set<String> members = PatchRequestMembers.resolve(typeElement, metadata);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class PatchRequestMembers {

    /** The id field name shared with the DTO artefact writer. */
    private static final String ID_FIELD = "id";

    private PatchRequestMembers() {

        // Not instantiable
    }

    /**
     * Resolves the patch-request member field names from a
     * language-neutral declaration, so both front ends narrow the
     * generated applier identically.
     *
     * @param  source   the annotated declaration.
     * @param  metadata the resolved entity metadata.
     * @return          the patch-request member field names; empty
     *                  for SAME / SINGLE topology.
     */
    public static Set<String> resolve(final SourceType source, final EntityMetadata metadata) {

        if (metadata.bodyTypes().patchRequest() == null) {

            return Set.of();
        }
        return membersOf(source, metadata, DtoTarget.PATCH_REQUEST);
    }

    /**
     * Projects the entity's DTO membership onto one target.
     *
     * @param  source   the annotated declaration.
     * @param  metadata the resolved entity metadata.
     * @param  target   the DTO target to project onto.
     * @return          the member field names, in declaration order.
     */
    private static
        Set<String> membersOf(final SourceType source, final EntityMetadata metadata, final DtoTarget target) {

        final List<PropertyDescriptor> propertiesWithId = new ArrayList<>(metadata.properties().size() + 1);
        propertiesWithId
            .add(new PropertyDescriptor(ID_FIELD, metadata.boxedIdType(), List.of(), false, false, false, null));
        propertiesWithId.addAll(metadata.properties());
        final Map<String, DtoFieldOverride> overrides = DtoFieldOverrideResolver.resolve(source);
        return DtoMembershipResolver.membersIn(propertiesWithId, ID_FIELD, Set.of(), overrides,
            SourceDtoConfigReader.read(source), target);
    }
}

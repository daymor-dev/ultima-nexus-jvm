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

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoFieldOverride;
import dev.daymor.ultimanexus.jvm.processor.common.DtoMembership;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.IdBridgeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.DtoFieldOverrideResolver;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.DtoMembershipResolver;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves which properties belong to which generated body.
 *
 * <p>
 * One place, because two generators need the same answer and a second walk of
 * the properties is how they came to disagree: the Java records asked the
 * membership resolver, while the multiplatform records walked
 * {@code metadata.properties()} directly and therefore carried members the
 * server record does not have. A client that sent one had the key dropped by
 * the converter, and on read the member decoded to {@code null} forever — a
 * permanently dead field the framework itself typed.
 * </p>
 *
 * <p>
 * The id is prepended here rather than by each caller, because membership is
 * resolved over the property list <em>including</em> the id: whether the id
 * appears on a write body is itself one of the resolver's decisions, and a
 * caller that forgot the id would get a different answer for every field.
 * </p>
 *
 * {@snippet :
 * DtoMembership membership = DtoMembershipPlan.resolve(metadata, sourceType, environment);
 *
 * if (membership.includesIn("tags", DtoTarget.RESPONSE)) {
 *
 *     // the server's response record carries it, so the client's may too
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class DtoMembershipPlan {

    /** The id field name membership is resolved against. */
    public static final String ID_FIELD = "id";

    private DtoMembershipPlan() {

        // Not instantiable
    }

    /**
     * Returns the property list membership is resolved over — the entity's
     * properties with the id prepended.
     *
     * @param  metadata the entity being generated for.
     * @return          the properties including the id, in emission order.
     */
    public static List<PropertyDescriptor> propertiesWithId(final EntityMetadata metadata) {

        final List<PropertyDescriptor> withId = new ArrayList<>(metadata.properties().size() + 1);

        withId.add(new PropertyDescriptor(ID_FIELD, metadata.boxedIdType(), List.of(), false, false, false, null));
        withId.addAll(metadata.properties());
        return List.copyOf(withId);
    }

    /**
     * Resolves the membership of every property, including the id.
     *
     * @param  properties  the properties to resolve over, id included.
     * @param  dtoConfig   the resolved DTO configuration.
     * @param  idBridge    the client-supplied-id bridge, or {@code null} when
     *                     the server allocates ids.
     * @param  sourceType  the user-annotated source type, for error reporting.
     * @param  environment the host compiler services, for error reporting.
     * @return             which targets each property belongs to.
     */
    public static DtoMembership resolve(
        final List<PropertyDescriptor> properties, final DtoConfig dtoConfig, final @Nullable IdBridgeInfo idBridge,
        final SourceType sourceType, final SourceEnvironment environment) {

        final DtoMembershipResolver.IdAllocation idAllocation;

        if (idBridge == null) {

            idAllocation = DtoMembershipResolver.IdAllocation.SERVER_ALLOCATED;
        } else {

            idAllocation = DtoMembershipResolver.IdAllocation.CLIENT_SUPPLIED;
        }
        final Map<String, DtoFieldOverride> overrides = DtoFieldOverrideResolver.resolve(sourceType);

        return DtoMembershipResolver.resolve(properties, ID_FIELD, Set.of(), overrides, dtoConfig, idAllocation,
            new DtoMembershipResolver.Reporting(sourceType, environment));
    }
}

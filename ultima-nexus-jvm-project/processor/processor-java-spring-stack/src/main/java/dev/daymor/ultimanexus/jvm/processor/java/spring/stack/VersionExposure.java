/*
 * Copyright (C) 2026 daymor.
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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.DtoTarget;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoMembership;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Decides whether the response record of a versioned entity publishes the row's version, and shapes the pieces that do
 * it.
 *
 * <p>
 * The version is the optimistic-lock column the framework adds to a {@code versioned = true} entity. It already
 * drives the {@code ETag} header of a single-row read; publishing it in the body as a {@code version} component of
 * the response record, list pages included, lets a client that works offline store it with the row and send it back
 * as {@code If-Match}. The domain type has no version, so the entity mapper records it against each instance it builds
 * ({@code VersionLedger}) and the response mapper reads it back: the same source of truth as the header.
 * </p>
 *
 * <p>
 * Only the response record of the {@code SPLIT} mode gets the component. A request never carries it: the client names
 * a version in {@code If-Match}, not in the body, and the {@code SINGLE} mode's one record is also the request (and the
 * argument of the generated forms' constructor calls), so it keeps no version. Nothing is added when the entity stores
 * no version, when it already
 * declares a {@code version} property of its own, when its wire types or mappers are hand-written (the generated mapper
 * that would fill the component is then not in play), or when the request and response are the domain type itself.
 * </p>
 *
 * {@snippet :
 *
 * DtoMembership membership = VersionExposure.of(resolved, metadata, dtoConfig);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class VersionExposure {

    /** The name of the response component that carries the version. */
    static final String VERSION = "version";

    private VersionExposure() {

        // Not instantiable
    }

    /**
     * Adds the version to the membership of the records that publish it.
     *
     * @param  membership the resolved membership.
     * @param  metadata   the entity.
     * @param  dtoConfig  the resolved {@code @GenerateDto} configuration.
     * @return            the membership, with {@code version} in the response record when it publishes it.
     */
    static DtoMembership of(final DtoMembership membership, final EntityMetadata metadata, final DtoConfig dtoConfig) {

        if (!publishes(metadata, dtoConfig)) {

            return membership;
        }
        final Map<String, Set<DtoTarget>> byField = new LinkedHashMap<>(membership.byField());
        byField.put(VERSION, new LinkedHashSet<>(List.of(DtoTarget.RESPONSE)));
        return new DtoMembership(byField);
    }

    /**
     * Returns the entity whose version the entity mapper records, when the response publishes it.
     *
     * @param  metadata  the entity.
     * @param  dtoConfig the resolved {@code @GenerateDto} configuration.
     * @return           the entity type, or {@code null} when nothing is published.
     */
    static @Nullable TypeName recordedFrom(final EntityMetadata metadata, final DtoConfig dtoConfig) {

        if (!publishes(metadata, dtoConfig)) {

            return null;
        }
        return metadata.entityTypeName();
    }

    /**
     * Adds a {@code version} component to a record that publishes it.
     *
     * @param  properties the record's properties.
     * @param  membership the membership, possibly naming {@code version}.
     * @param  target     the record being written.
     * @return            the properties, with the version appended when the record publishes it.
     */
    static List<PropertyDescriptor> withVersion(
        final List<PropertyDescriptor> properties, final DtoMembership membership, final DtoTarget target) {

        if (!membership.includesIn(VERSION, target) || declares(properties)) {

            return properties;
        }
        final List<PropertyDescriptor> extended = new ArrayList<>(properties);
        extended.add(new PropertyDescriptor(VERSION, TypeName.get(Long.class),
            List.of(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build()), false, false, false, null));
        return List.copyOf(extended);
    }

    /**
     * Returns the generated records whose mapper fills the version.
     *
     * @param  membership the membership, possibly naming {@code version}.
     * @param  typology   the resolved per-layer naming.
     * @param  dtoConfig  the resolved {@code @GenerateDto} configuration.
     * @return            the record types, empty when nothing is published.
     */
    static List<ClassName> exposedOn(
        final DtoMembership membership, final DtoTypology typology, final DtoConfig dtoConfig) {

        if (membership.includesIn(VERSION, DtoTarget.RESPONSE)) {

            return List.of(typology.responseTypeOr(typology.dtoMapperType()));
        }
        return List.of();
    }

    /**
     * Returns whether the Kotlin response model of the entity has a {@code version} property.
     *
     * @param  metadata the entity.
     * @return          whether the record declares a version, or a versioned entity has a separate response record.
     */
    static boolean modelCarriesVersion(final EntityMetadata metadata) {

        return declares(metadata.properties())
            || metadata.versioned() && metadata.dtoContext().dtoConfig().mode() == DtoConfig.Mode.SPLIT;
    }

    private static boolean declares(final List<PropertyDescriptor> properties) {

        return properties.stream().anyMatch(property -> VERSION.equals(property.fieldName()));
    }

    private static boolean publishes(final EntityMetadata metadata, final DtoConfig dtoConfig) {

        return metadata.versioned()
            && !metadata.naming().dtoTypology().isSame()
            && dtoConfig.mode() == DtoConfig.Mode.SPLIT
            && dtoConfig.effectiveDtoMapperClass().isEmpty()
            && dtoConfig.effectiveEntityMapperClass().isEmpty()
            && dtoConfig.responseClass().isEmpty()
            && dtoConfig.dtoClass().isEmpty()
            && !declares(metadata.properties());
    }
}

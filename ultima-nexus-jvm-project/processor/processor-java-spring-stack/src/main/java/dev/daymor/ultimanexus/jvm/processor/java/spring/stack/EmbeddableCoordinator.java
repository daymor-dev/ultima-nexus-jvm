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
import java.util.Map;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.ElementCollectionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EmbeddableClassGenerator;

/**
 * Generates the {@code @Embeddable} companion classes declared in
 * {@link EntityMetadata#embeddableTypes()}.
 *
 * <p>
 * Each embeddable is emitted as a standalone JPA type next to the
 * entity; the entity references the generated class via its
 * {@link EmbeddableTypeInfo#generatedClassName()}.
 * </p>
 *
 * <p>
 * When an embeddable's source record carries a record component
 * classified as a nested {@code @ElementCollection} (e.g.
 * {@code List<String> phoneNumbers} inside an
 * {@code @Embeddable Address}), the
 * {@code embeddableElementCollections} map carries the resolved
 * {@link ElementCollectionDescriptor} per generated embeddable
 * class. The descriptors are emitted on the generated embeddable
 * field via
 * {@code dev.daymor.ultimanexus.jvm.processor.java.jpa.ElementCollectionFieldBuilder},
 * which uses the owner entity's table name (carried by
 * {@link EntityMetadata#tableName()}) to default the
 * {@code @CollectionTable} / {@code @JoinColumn} attributes back to
 * the owner's identity column — the JPA-spec join behaviour for
 * collections nested inside an embeddable.
 * </p>
 *
 * {@snippet :
 *
 * final List<JavaFile> files = new ArrayList<>();
 *
 * new EmbeddableCoordinator(metadata, processorName, embeddableElementCollections).appendTo(files);
 * }
 *
 * @param  metadata                     the entity metadata
 *                                      supplying the embeddable
 *                                      catalogue and owner table
 *                                      name
 * @param  processorName                the canonical processor
 *                                      name forwarded to each
 *                                      generator
 * @param  embeddableElementCollections per-embeddable nested
 *                                      element-collection
 *                                      descriptor maps, keyed by
 *                                      the generated embeddable
 *                                      class name (empty when no
 *                                      nested element-collection
 *                                      is declared on any
 *                                      embeddable)
 * @author                              Malcolm Rozé
 * @since                               0.9.0
 */
record EmbeddableCoordinator(
    EntityMetadata metadata, String processorName,
    Map<ClassName, Map<String, ElementCollectionDescriptor>> embeddableElementCollections) {

    /**
     * Appends one {@link JavaFile} per embeddable declared in the
     * metadata to {@code sink}, skipping
     * {@link EmbeddableTypeInfo#directlyEmbedded() directly-embedded}
     * entries whose source type the user already owns.
     *
     * @param sink the destination list of Java files
     */
    @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
    void appendTo(final List<JavaFile> sink) {

        for (final EmbeddableTypeInfo info: metadata.embeddableTypes()) {

            if (info.directlyEmbedded()) {

                continue;
            }
            final Map<String, ElementCollectionDescriptor> descriptors
                = embeddableElementCollections.getOrDefault(info.generatedClassName(), Map.of());
            final String ownerTableName;

            if (descriptors.isEmpty()) {

                ownerTableName = null;
            } else {

                ownerTableName = metadata.tableName();
            }
            final EmbeddableClassGenerator generator = new EmbeddableClassGenerator(
                info.generatedClassName().packageName(), info.generatedClassName().simpleName(), info.properties(),
                processorName, info.classAnnotations(), descriptors, ownerTableName);
            sink.add(generator.generate());
        }
    }
}

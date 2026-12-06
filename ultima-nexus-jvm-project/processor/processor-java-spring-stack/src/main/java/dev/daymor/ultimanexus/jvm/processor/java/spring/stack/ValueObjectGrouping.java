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

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.java.dto.FlattenedGroup;

/**
 * Answers, in one place, whether a value-object grouping reached the domain type.
 *
 * <p>
 * A field-level {@code @ValueObject} renames several flat members into one
 * nested holder. Every generator that emits a <em>type</em> reads the grouped
 * view — the entity, the DTOs, the generated domain model. The one thing that
 * does not change is the user's own record: it still declares the flat
 * components, because the framework does not rewrite the source.
 * </p>
 *
 * <p>
 * So when the domain is that record, two shapes are in play at once, and every
 * generator that bridges between them has to know which side it is writing.
 * Four of them needed the answer; deriving it four times is how the two views
 * drift apart, which is the defect this exists to prevent.
 * </p>
 *
 * {@snippet :
 *
 * if (ValueObjectGrouping.domainKeepsFlatMembers(metadata, domainType)) {
 *
 *     properties = ValueObjectGrouping.flattened(metadata, properties);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
public final class ValueObjectGrouping {

    private ValueObjectGrouping() {

        // Not instantiable
    }

    /**
     * Whether the domain type still declares the flat members of a grouping.
     *
     * @param  metadata   The entity's metadata.
     * @param  domainType The type the generator is reading or writing.
     * @return            Whether the domain is flat while the entity is grouped.
     */
    public static boolean domainKeepsFlatMembers(final EntityMetadata metadata, final ClassName domainType) {

        return hasGrouping(metadata) && !domainType.equals(metadata.entityTypeName());
    }

    /**
     * Whether any grouping was declared at all.
     *
     * @param  metadata The entity's metadata.
     * @return          Whether a grouping exists.
     */
    public static boolean hasGrouping(final EntityMetadata metadata) {

        return metadata.embeddableTypes().stream().anyMatch(EmbeddableTypeInfo::flatFields);
    }

    /**
     * Whether a property is a holder the domain type never declared.
     *
     * @param  metadata The entity's metadata.
     * @param  property The property under consideration.
     * @return          Whether it is a grouped holder.
     */
    public static boolean isHolder(final EntityMetadata metadata, final PropertyDescriptor property) {

        return groupOf(metadata, property) != null;
    }

    /**
     * The properties with every grouped holder replaced by its flat members.
     *
     * @param  metadata   The entity's metadata.
     * @param  properties The grouped property list.
     * @return            The flat property list.
     */
    public static
        List<PropertyDescriptor> flattened(final EntityMetadata metadata, final List<PropertyDescriptor> properties) {

        final List<PropertyDescriptor> flat = new ArrayList<>(properties.size());

        for (final PropertyDescriptor property: properties) {

            final EmbeddableTypeInfo group = groupOf(metadata, property);

            if (group == null) {

                flat.add(property);
            } else {

                flat.addAll(group.properties());
            }
        }
        return flat;
    }

    /**
     * The properties addressable on one type, grouped or flat as that type is.
     *
     * <p>
     * A walker writes through the target's own builder: the entity has a setter
     * for the holder, and the user's own record has one per flat member. Asking
     * the wrong shape emits a call that does not exist.
     * </p>
     *
     * @param  metadata   The entity's metadata.
     * @param  walkedType The type being written.
     * @return            The addressable properties.
     */
    public static List<PropertyDescriptor> addressableOn(final EntityMetadata metadata, final ClassName walkedType) {

        if (walkedType.equals(metadata.entityTypeName())) {

            return metadata.properties();
        }
        return flattened(metadata, metadata.properties());
    }

    /**
     * The groupings a mapper has to bridge, or none when both ends agree.
     *
     * @param  metadata   The entity's metadata.
     * @param  domainType The type on the domain end of the mapper.
     * @return            The groupings to bridge.
     */
    public static List<FlattenedGroup> bridgedBy(final EntityMetadata metadata, final ClassName domainType) {

        if (!domainKeepsFlatMembers(metadata, domainType)) {

            return List.of();
        }

        return metadata.embeddableTypes()
            .stream()
            .filter(EmbeddableTypeInfo::flatFields)
            .map(info -> new FlattenedGroup(info.embeddedFieldName(), info.generatedClassName(),
                info.sourceFieldNames()))
            .toList();
    }

    /**
     * The grouping a property holds, or {@code null} when it holds none.
     *
     * @param  metadata The entity's metadata.
     * @param  property The property under consideration.
     * @return          The grouping, or {@code null}.
     */
    private static EmbeddableTypeInfo groupOf(final EntityMetadata metadata, final PropertyDescriptor property) {

        for (final EmbeddableTypeInfo info: metadata.embeddableTypes()) {

            if (info.flatFields() && info.embeddedFieldName().equals(property.fieldName())) {

                return info;
            }
        }
        return null;
    }
}

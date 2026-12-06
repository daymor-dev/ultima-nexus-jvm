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

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.DomainReferences;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.java.dto.AggregateReferenceBridge;

/**
 * Decides which associations the generated Domain&#8596;Entity mapper must
 * leave alone, which depends on who owns writing them.
 *
 * <p>
 * Writing an association is normally the related resource's own endpoint's
 * job, so the mapper ignores it on the way in. The exception is a backend
 * whose adapter writes the foreign key itself, reading the reference off
 * the entity it is handed: ignoring it there would drop the value before
 * the adapter ever sees it. Reading one back out is ignored only where the
 * store manages the association — it is lazily loaded, and the mapper runs
 * after the persistence session has closed. Where the adapter fetched the
 * related rows itself, ignoring them would throw away what it just read.
 * </p>
 *
 * <p>
 * A to-one that Spring Data JDBC stores as a typed id reference is converted by the mapper in both directions, by
 * the related row's id: the adapter does not set the foreign key any other way.
 * </p>
 *
 * <p>
 * A to-one whose domain holds the related model is the exception on the read
 * side: it is mapped through the related entity mapper's reference method,
 * which the service's transaction lets resolve, so the reference a row was
 * saved with is the reference it reads back with.
 * </p>
 *
 * {@snippet :
 *
 * if (MapperRelationshipPolicy.isIgnored(metadata, property, readDirection)) {
 *
 *     managed.add(property.fieldName());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
final class MapperRelationshipPolicy {

    /** The typed id reference Spring Data JDBC holds a to-one association as. */
    private static final ClassName AGGREGATE_REFERENCE
        = ClassName.get("org.springframework.data.jdbc.core.mapping", "AggregateReference");

    private MapperRelationshipPolicy() {

        // Not instantiable
    }

    /**
     * Returns whether the store holds the to-one reference as a typed id reference while the domain holds the
     * related model, which the mapper converts in both directions by the related row's id.
     *
     * @param  metadata the entity metadata.
     * @param  property the association being considered.
     * @return          whether the mapper carries it as a typed id.
     */
    static boolean heldAsTypedId(final EntityMetadata metadata, final PropertyDescriptor property) {

        return metadata.adapterPlan().hasJdbcOutput() && DomainReferences.mappedByReference(metadata, property);
    }

    /**
     * Returns whether the mapper reads this to-one back through the related entity's mapper: the domain holds the
     * related model and the store holds a row, not a typed id reference.
     *
     * @param  metadata the entity metadata.
     * @param  property the association being considered.
     * @return          whether the related entity mapper converts it.
     */
    static boolean readsThroughRelatedMapper(final EntityMetadata metadata, final PropertyDescriptor property) {

        return DomainReferences.mappedByReference(metadata, property) && !heldAsTypedId(metadata, property);
    }

    /**
     * Returns the conversions the entity mapper needs for the to-one references the store holds as a typed id
     * reference.
     *
     * @param  metadata the entity metadata.
     * @return          one bridge per such reference, empty for a store that holds none that way.
     */
    static List<AggregateReferenceBridge> typedIdBridges(final EntityMetadata metadata) {

        return metadata.properties()
            .stream()
            .filter(PropertyDescriptor::isRelationship)
            .filter(property -> heldAsTypedId(metadata, property))
            .map(property -> new AggregateReferenceBridge(property.relationship().targetModelType(),
                AGGREGATE_REFERENCE, property.relationship().targetEntityType(), metadata.boxedIdType()))
            .toList();
    }

    /**
     * Returns whether the mapper must leave this association alone.
     *
     * @param  metadata          the entity metadata.
     * @param  property          the association being considered.
     * @param  relationshipsOnly whether this is the read direction.
     * @return                   whether the mapper must ignore it.
     */
    static boolean isIgnored(
        final EntityMetadata metadata, final PropertyDescriptor property, final boolean relationshipsOnly) {

        // Spring Data JDBC keeps a many-to-many's members in the entity's transient field for the adapter to write
        // into the join table; the mapper must neither read the (never loaded) field back nor convert the members.
        if (metadata.adapterPlan().hasJdbcOutput()
            && property.relationship().type() == RelationshipDescriptor.Type.MANY_TO_MANY) {

            return true;
        }
        final boolean carried = metadata.adapterPlan().hasR2dbcOutput() && property.relationship().isToOne()
            || heldAsTypedId(metadata, property)
            || relationshipsOnly && DomainReferences.mappedByReference(metadata, property);

        if (carried) {

            return false;
        }
        return !relationshipsOnly || metadata.adapterPlan().hasJpaOutput();
    }
}

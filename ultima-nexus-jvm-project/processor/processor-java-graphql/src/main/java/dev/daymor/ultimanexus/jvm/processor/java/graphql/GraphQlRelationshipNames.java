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

package dev.daymor.ultimanexus.jvm.processor.java.graphql;

import java.util.Objects;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;

/**
 * Resolves the names a batched relationship's generated code refers to.
 *
 * <p>
 * A relationship is described by three different names that are easy to
 * confuse: the user-written source type, the generated entity the service
 * actually returns, and the field on the related row pointing back at the
 * parent. Answering all three in one place keeps a resolver from being
 * generated against a type or accessor that does not exist.
 * </p>
 *
 * {@snippet :
 *
 * ClassName service = GraphQlRelationshipNames.serviceType(property);
 * }
 *
 * @author Malcolm Rozé
 * @see    "GraphQlBatchMappingEmitter"
 * @since  0.9.0
 */
public final class GraphQlRelationshipNames {

    /** Suffix of the generated service a related entity is read through. */
    private static final String SERVICE_SUFFIX = "Service";

    /** Field-name suffix of an injected relationship-reading service. */
    private static final String LOADER_SUFFIX = "Loader";

    private GraphQlRelationshipNames() {

        // Not instantiable
    }

    /**
     * Returns the generated service the related entity is read through.
     *
     * <p>
     * The service is named after the user-written source type, while the
     * rows it returns are the generated entity — the two names differ by
     * the entity suffix, so each has to come from its own side.
     * </p>
     *
     * @param  property the relationship property.
     * @return          the related entity's service type.
     */
    public static ClassName serviceType(final PropertyDescriptor property) {

        final ClassName source = relationshipOf(property).targetSourceType();
        return ClassName.get(source.packageName(), source.simpleName() + SERVICE_SUFFIX);
    }

    /**
     * Returns the type the related rows actually arrive as.
     *
     * <p>
     * The generated service reads and returns the generated entity, not
     * the user-written source record, so a resolver typed on the source
     * would not compile.
     * </p>
     *
     * @param  property the relationship property.
     * @return          the related entity type.
     */
    public static ClassName targetType(final PropertyDescriptor property) {

        return relationshipOf(property).targetEntityType();
    }

    /**
     * Returns the field holding the service a relationship is read
     * through.
     *
     * @param  property the relationship property.
     * @return          the service field name.
     */
    public static String loaderField(final PropertyDescriptor property) {

        return property.fieldName() + LOADER_SUFFIX;
    }

    /**
     * Returns the entity accessor of a property.
     *
     * <p>
     * The generated entity is a class with bean accessors even when the
     * user declared the source as a record, so the field name alone does
     * not name a readable method.
     * </p>
     *
     * @param  fieldName the property's field name.
     * @return           the getter name.
     */
    public static String getter(final String fieldName) {

        return "get" + Character.toUpperCase(fieldName.charAt(0)) + fieldName.substring(1);
    }

    /**
     * Returns the field on the related entity pointing back at the
     * parent.
     *
     * <p>
     * That is exactly what {@code mappedBy} names on a bidirectional
     * association, and it is what both the batched query's filter path
     * and the regrouping key are read from. A collection without it is
     * never batched, so this is only ever called where it is present.
     * </p>
     *
     * @param  relationship the relationship metadata.
     * @return              the back-reference field name.
     */
    public static String backReference(final RelationshipDescriptor relationship) {

        return relationship.mappedBy();
    }

    /**
     * Returns the relationship metadata of a relationship property.
     *
     * @param  property the relationship property.
     * @return          the relationship metadata.
     */
    public static RelationshipDescriptor relationshipOf(final PropertyDescriptor property) {

        return Objects.requireNonNull(property.relationship(), "relationship");
    }
}

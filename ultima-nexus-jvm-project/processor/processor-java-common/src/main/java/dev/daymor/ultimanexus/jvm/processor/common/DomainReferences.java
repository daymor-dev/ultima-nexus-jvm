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

package dev.daymor.ultimanexus.jvm.processor.common;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

/**
 * Decides the type a domain model holds a related type as, and whether a to-one
 * reference is carried between the model and its stored entity.
 *
 * <p>
 * A plain record gets a generated {@code {Source}Model} as its domain type — a
 * separate class, not a subtype of the record. A reference to such a type is
 * therefore held as the related <em>model</em>, never as the related record:
 * the model is what the related type's own mapper produces when the row is
 * read, and it is what can be constructed from an id alone, which is what a
 * reference named by a request path needs. Every generator that emits, reads or
 * writes that field asks here, so the model, its mappers, its persistence
 * adapter and the controllers setting a parent from the path agree on one type.
 * </p>
 *
 * <p>
 * A collection holds its elements the same way. The model is serializable
 * through its identity interface, and the plain record is not, so a collection
 * of records would make the model fail to serialize.
 * </p>
 *
 * {@snippet :
 *
 * TypeName shelf = DomainReferences.modelFieldType(bookShelf); // ShelfModel, not Shelf
 *
 * if (DomainReferences.mappedByReference(bookMetadata, bookShelf)) {
 *
 *     // the entity mapper reads it through ShelfEntityMapper; the adapter writes it by id
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationshipDescriptor#targetModelType()
 * @since  0.9.0
 */
public final class DomainReferences {

    private DomainReferences() {

        // Not instantiable
    }

    /**
     * Returns the type a generated model holds the property as.
     *
     * @param  property the property the model mirrors.
     * @return          the related model, or a collection of it, when the
     *                  target has one; the declared type otherwise.
     */
    public static TypeName modelFieldType(final PropertyDescriptor property) {

        if (!heldAsRelatedModel(property)) {

            return property.type();
        }
        final ClassName related = property.relationship().targetModelType();

        if (property.type() instanceof final ParameterizedTypeName collection) {

            return ParameterizedTypeName.get(collection.rawType, related);
        }
        return related;
    }

    /**
     * Returns the related type a generated model holds for the relationship:
     * the reference itself, or each element of a collection.
     *
     * @param  property a relationship property the model mirrors.
     * @return          the related model when the model is re-typed, the
     *                  related type the source declared otherwise.
     */
    public static ClassName heldTargetType(final PropertyDescriptor property) {

        if (heldAsRelatedModel(property)) {

            return property.relationship().targetModelType();
        }
        return property.relationship().targetSourceType();
    }

    /**
     * Returns whether a generated model holds the property as the related
     * model rather than as the type the source declared.
     *
     * @param  property the property the model mirrors.
     * @return          whether the model re-types it.
     */
    public static boolean heldAsRelatedModel(final PropertyDescriptor property) {

        if (!owningToOne(property) && !isCollection(property)) {

            return false;
        }
        final RelationshipDescriptor relationship = property.relationship();
        return relationship.generatesDistinctModel()
            && !relationship.targetModelType().equals(relationship.targetSourceType());
    }

    /**
     * Returns the type the owner's domain holds the property as.
     *
     * @param  owner    the owning entity.
     * @param  property one of its properties.
     * @return          the domain field type.
     */
    public static TypeName domainFieldType(final EntityMetadata owner, final PropertyDescriptor property) {

        final boolean toOne = property.isRelationship() && property.relationship().isToOne();

        if (toOne && entityIsDomain(owner)) {

            return property.relationship().targetEntityType();
        }

        if (property.isRelationship() && usesGeneratedModel(owner)) {

            return modelFieldType(property);
        }
        return property.type();
    }

    /**
     * Returns whether the reference is carried between the owner's domain and
     * its stored entity: read through the related type's own mapper, written
     * by the related row's id.
     *
     * <p>
     * Only a reference whose domain type is the related type's domain model
     * can be: that is the type the related mapper produces. A store that
     * carries its generated entity end to end already holds the reference as
     * the related entity, and a collection is served by its own link surface.
     * </p>
     *
     * @param  owner    the owning entity.
     * @param  property one of its properties.
     * @return          whether the reference is mapped by reference.
     */
    public static boolean mappedByReference(final EntityMetadata owner, final PropertyDescriptor property) {

        if (!owningToOne(property) || entityIsDomain(owner)) {

            return false;
        }
        final RelationshipDescriptor relationship = property.relationship();
        return relationship.generatesDistinctModel()
            && domainFieldType(owner, property).equals(relationship.targetModelType());
    }

    private static boolean isCollection(final PropertyDescriptor property) {

        return property.isRelationship() && property.relationship().isCollection();
    }

    private static boolean owningToOne(final PropertyDescriptor property) {

        return property.isRelationship()
            && property.relationship().isToOne()
            && property.relationship().mappedBy().isEmpty();
    }

    // With no DTO topology, or on a stack carrying its generated entity end to end, the entity is the
    // domain model and holds the related entity.
    private static boolean entityIsDomain(final EntityMetadata owner) {

        return owner.naming().dtoTypology().isSame() || owner.adapterPlan().carriesGeneratedEntityEndToEnd();
    }

    private static boolean usesGeneratedModel(final EntityMetadata owner) {

        final DtoTypology typology = owner.naming().dtoTypology();
        final ClassName domain = typology.domainType();

        return !entityIsDomain(owner) && domain != null && !domain.equals(owner.sourceTypeName());
    }
}

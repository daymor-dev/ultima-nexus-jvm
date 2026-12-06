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

import java.util.List;

import com.squareup.javapoet.ClassName;

/**
 * Describes a relational-model association detected during
 * annotation processing.
 *
 * <p>
 * A {@code RelationshipDescriptor} carries all the metadata
 * needed to generate the correct relationship annotations (the
 * backend-specific {@code @ManyToOne}, {@code @OneToMany},
 * {@code @ManyToMany}, {@code @OneToOne} equivalents, emitted by
 * the registered persistence
 * {@link dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension})
 * and the related code (helper methods, sub-resource endpoints).
 * It is attached to a {@link PropertyDescriptor} when the property
 * represents an association rather than a scalar field.
 * </p>
 *
 * <p>
 * Related data is grouped into four cohesive sub-records:
 * </p>
 * <ul>
 * <li>{@link RelationshipKind} — type and target classes;</li>
 * <li>{@link RelationshipMapping} — bidirectional / mappedBy /
 * inverse-side field / target soft-delete flag;</li>
 * <li>{@link RelationshipPersistence} — cascade, orphan removal,
 * join column / table;</li>
 * <li>{@link RelationshipCodegen} — which helper methods and
 * controller endpoints to generate.</li>
 * </ul>
 *
 * {@snippet :
 *
 * RelationshipKind kind = new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE,
 *     ClassName.get("com.example", "CompanyEntity"), ClassName.get("com.example", "Company"));
 *
 * RelationshipMapping mapping = new RelationshipMapping(false, "", "company", false);
 *
 * RelationshipPersistence persistence = new RelationshipPersistence(false, List.of(), "", false);
 *
 * RelationshipDescriptor rel = new RelationshipDescriptor(kind, mapping, persistence, RelationshipCodegen.NONE);
 *
 * boolean isManyToOne = rel.type() == RelationshipDescriptor.Type.MANY_TO_ONE; // true
 * }
 *
 * @param  kind         the relationship type and targets
 * @param  mapping      the bidirectional-mapping metadata
 * @param  persistence  the persistence-level configuration
 * @param  codegen      the codegen flags
 * @param  targetAccess what acting on the related type's rows takes
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
public record RelationshipDescriptor(
    RelationshipKind kind, RelationshipMapping mapping, RelationshipPersistence persistence,
    RelationshipCodegen codegen, TargetAccess targetAccess) {

    /**
     * Creates a relationship to a related type that declares no ownership.
     *
     * <p>
     * The common case, and the only one a relationship can be built with before
     * its related type has been read.
     * </p>
     *
     * @param kind        the relationship type and targets
     * @param mapping     the bidirectional-mapping metadata
     * @param persistence the persistence-level configuration
     * @param codegen     the codegen flags
     */
    public RelationshipDescriptor(
        final RelationshipKind kind, final RelationshipMapping mapping, final RelationshipPersistence persistence,
        final RelationshipCodegen codegen) {

        this(kind, mapping, persistence, codegen, TargetAccess.NONE);
    }

    /**
     * Convenience factory for a simple relationship with no
     * codegen flags set.
     *
     * @param  type             the relationship type
     * @param  targetEntityType the target entity class name
     * @param  targetSourceType the target source class name
     * @param  inverseFieldName the inverse field name
     * @return                  the constructed descriptor
     */
    public static RelationshipDescriptor simple(
        final Type type, final ClassName targetEntityType, final ClassName targetSourceType,
        final String inverseFieldName) {

        return new RelationshipDescriptor(new RelationshipKind(type, targetEntityType, targetSourceType),
            new RelationshipMapping(false, "", inverseFieldName, false),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
    }

    /**
     * Relational-model cardinality supported by the processor.
     * These cardinalities map cleanly onto JPA annotations
     * ({@code @ManyToOne}, {@code @OneToMany}, …) but the
     * vocabulary itself is backend-neutral — the same names appear
     * in SQL, jOOQ, Spring Data JDBC, and most relational mappers.
     */
    public enum Type {

        /** Many-to-one association. */
        MANY_TO_ONE,

        /** One-to-one association. */
        ONE_TO_ONE,

        /** One-to-many association. */
        ONE_TO_MANY,

        /** Many-to-many association. */
        MANY_TO_MANY
    }

    /**
     * Returns the relationship type.
     *
     * @return the relational-model cardinality
     */
    public Type type() {

        return kind.type();
    }

    /**
     * Returns the generated-entity class name of the related type.
     *
     * @return the target entity class name
     */
    public ClassName targetEntityType() {

        return kind.targetEntityType();
    }

    /**
     * Returns the source class name of the related type.
     *
     * @return the target source class name
     */
    public ClassName targetSourceType() {

        return kind.targetSourceType();
    }

    /**
     * Returns the REST collection path the related type's endpoints are mapped
     * under.
     *
     * <p>
     * It is the path the related type declares, or the one derived from its
     * name when it declares none — resolved once, where the related type's
     * declaration is read, so every URL pointing at it (a HATEOAS link, a
     * sub-resource mapping, a typed-client call, a generated test) agrees with
     * the controller that serves it.
     * </p>
     *
     * {@snippet :
     *
     * String href = urlPrefix + relationship.targetRestPath() + "/" + targetId; // "/catalogue/42"
     * }
     *
     * @return the related type's REST collection path
     */
    public String targetRestPath() {

        return kind.targetRestPath();
    }

    /**
     * Returns the type a read of the related rows returns.
     *
     * <p>
     * A read surface returns the domain model, never the persistence
     * entity: the entity is a store type, and typing a response on it
     * leaks the schema into the wire contract. When the related type
     * generates no distinct model, its entity <em>is</em> its model and
     * this is the same class — which is what lets a caller use it
     * unconditionally. When it does, the model is the class its own
     * mapper produces: the generated {@code {Source}Model} for a plain
     * record, which is a separate class from the record rather than a
     * subtype of it, or the source type itself when that already is one.
     * </p>
     *
     * @return the related domain-model class name
     */
    public ClassName targetModelType() {

        if (!generatesDistinctModel()) {

            return kind.targetEntityType();
        }
        final ClassName domain = kind.targetDomainType();

        if (domain == null) {

            return kind.targetSourceType();
        }
        return domain;
    }

    /**
     * Returns the reads the related type declared on its side of this
     * relationship, which this side — the one holding the key — serves.
     *
     * @return the inverse side's declared reads, {@link InverseReads#NONE}
     *         when it declared none.
     */
    public InverseReads inverseReads() {

        return kind.inverseReads();
    }

    /**
     * Returns this relationship carrying the reads the related type declared
     * on its side.
     *
     * @param  reads the inverse side's declared reads.
     * @return       the relationship carrying them.
     */
    public RelationshipDescriptor withInverseReads(final InverseReads reads) {

        return new RelationshipDescriptor(kind.withInverseReads(reads), mapping, persistence, codegen, targetAccess);
    }

    /**
     * Returns this relationship knowing what acting on the related type's rows
     * requires.
     *
     * @param  access the related type's access requirements.
     * @return        the relationship with its target access set.
     */
    public RelationshipDescriptor withTargetAccess(final TargetAccess access) {

        return new RelationshipDescriptor(kind, mapping, persistence, codegen, access);
    }

    /**
     * Returns this relationship knowing the REST collection path the related
     * type's endpoints are mapped under.
     *
     * {@snippet :
     *
     * RelationshipDescriptor resolved = relationship.withTargetRestPath("/api/catalogue");
     * }
     *
     * @param  path the related type's resolved REST path.
     * @return      the relationship carrying it.
     */
    public RelationshipDescriptor withTargetRestPath(final String path) {

        return new RelationshipDescriptor(kind.withTargetRestPath(path), mapping, persistence, codegen, targetAccess);
    }

    /**
     * Returns whether reading the related rows needs a mapping step.
     *
     * <p>
     * The store loads the related entity while the surface returns the
     * model. Whether those differ is decided by the related type's own
     * DTO mode rather than by comparing the two class names: a type that
     * collapses the two still has a source name distinct from its
     * generated entity's, so the names differ even when the types do
     * not. The presence of its mapper is the reliable signal, and it is
     * resolved from the related type's annotations when the relationship
     * is read.
     * </p>
     *
     * @return whether the related entity and model are different types
     */
    public boolean generatesDistinctModel() {

        return kind.targetEntityMapperType() != null;
    }

    /**
     * Returns the related type's generated Domain-to-Entity mapper.
     *
     * <p>
     * The mapper belongs to the related type rather than to the entity
     * declaring the relationship, so it is resolved from that type's own
     * annotations when the relationship is read.
     * </p>
     *
     * @return                       the related entity mapper class name
     * @throws IllegalStateException when the related type generates no
     *                               mapper, which
     *                               {@link #generatesDistinctModel()}
     *                               reports first
     */
    public ClassName targetEntityMapperType() {

        final ClassName mapper = kind.targetEntityMapperType();

        if (mapper == null) {

            throw new IllegalStateException("The related type "
                + kind.targetSourceType()
                + " generates no entity mapper because its entity is its domain model.");
        }
        return mapper;
    }

    /**
     * Returns whether the relationship is bidirectional.
     *
     * @return {@code true} if bidirectional
     */
    public boolean bidirectional() {

        return mapping.bidirectional();
    }

    /**
     * Returns the {@code mappedBy} attribute value.
     *
     * @return the {@code mappedBy} value (empty when absent)
     */
    public String mappedBy() {

        return mapping.mappedBy();
    }

    /**
     * Returns the inverse-side field name.
     *
     * @return the inverse field name
     */
    public String inverseFieldName() {

        return mapping.inverseFieldName();
    }

    /**
     * Returns whether the target entity uses
     * {@code @SoftDelete}.
     *
     * @return {@code true} when the target is soft-deleted
     */
    public boolean targetSoftDelete() {

        return mapping.targetSoftDelete();
    }

    /**
     * Returns whether orphan removal is enabled.
     *
     * @return {@code true} if orphan removal is enabled
     */
    public boolean orphanRemoval() {

        return persistence.orphanRemoval();
    }

    /**
     * Returns the cascade operations.
     *
     * @return the cascade operations
     */
    public List<String> cascade() {

        return persistence.cascade();
    }

    /**
     * Returns the join column name.
     *
     * @return the join column name (empty when auto-derived)
     */
    public String joinColumn() {

        return persistence.joinColumn();
    }

    /**
     * Returns whether a direct join table is used for
     * {@code @ManyToMany}.
     *
     * @return {@code true} when a join table is used
     */
    public boolean joinTable() {

        return persistence.joinTable();
    }

    /**
     * Returns whether a paginated finder should be generated.
     *
     * @return {@code true} when find is enabled
     */
    public boolean find() {

        return codegen.find();
    }

    /**
     * Returns whether a count method should be generated.
     *
     * @return {@code true} when count is enabled
     */
    public boolean count() {

        return codegen.count();
    }

    /**
     * Returns whether an exists method should be generated.
     *
     * @return {@code true} when exists is enabled
     */
    public boolean exists() {

        return codegen.exists();
    }

    /**
     * Returns whether link / unlink operations should be
     * generated.
     *
     * @return {@code true} when link is enabled
     */
    public boolean link() {

        return codegen.link();
    }

    /**
     * Returns whether a sub-resource controller should be
     * generated.
     *
     * @return {@code true} when sub-resource is enabled
     */
    public boolean subResource() {

        return codegen.subResource();
    }

    /**
     * Returns whether the parent endpoint accepts wholesale
     * relationship replacement via JSON Patch and JSON Merge
     * Patch. Only meaningful for collection-valued relationships
     * (@OneToMany, @ManyToMany).
     *
     * @return {@code true} when patchable wholesale-replace is
     *         enabled
     */
    public boolean patchable() {

        return codegen.patchable();
    }

    /**
     * Returns whether the parent entity's HATEOAS-aware response
     * advertises this relationship as a {@code _links} entry.
     *
     * @return {@code true} when the relationship is included in
     *         the HATEOAS link surface (default), {@code false}
     *         when the application has opted out
     */
    public boolean hateoasLink() {

        return codegen.hateoasLink();
    }

    /**
     * Returns whether this relationship is collection-valued
     * ({@code @OneToMany} or {@code @ManyToMany}).
     *
     * @return {@code true} for collection-valued relationships
     */
    public boolean isCollection() {

        return type() == Type.ONE_TO_MANY || type() == Type.MANY_TO_MANY;
    }

    /**
     * Returns whether this relationship is a to-one association
     * ({@code @ManyToOne} or {@code @OneToOne}).
     *
     * @return {@code true} for to-one associations
     */
    public boolean isToOne() {

        return type() == Type.MANY_TO_ONE || type() == Type.ONE_TO_ONE;
    }

    /**
     * Returns whether the association is fetched lazily.
     *
     * <p>
     * To-one associations are lazy by default unless the target
     * entity opts into soft-delete (some backends, notably
     * Hibernate 7's {@code @SoftDelete} via issue HHH-17463,
     * force {@code EAGER} fetching for a soft-deleted target).
     * Collection-valued associations are always lazy.
     * </p>
     *
     * @return {@code true} when fetched lazily
     */
    public boolean isLazy() {

        return isCollection() || !targetSoftDelete();
    }
}

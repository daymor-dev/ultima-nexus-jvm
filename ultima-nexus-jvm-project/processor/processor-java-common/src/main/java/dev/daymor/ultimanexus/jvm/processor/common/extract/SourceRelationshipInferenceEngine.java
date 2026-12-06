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

package dev.daymor.ultimanexus.jvm.processor.common.extract;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.ChildrenCreation;
import dev.daymor.ultimanexus.jvm.processor.common.ChildrenEditing;
import dev.daymor.ultimanexus.jvm.processor.common.InverseReads;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.DtoTypologyFactory;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.RestPathResolver;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SourceOwnershipConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.security.SourceSecurityConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScopeReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * Infers a {@link RelationshipDescriptor} from a property's type and
 * annotations.
 *
 * <p>
 * A property annotated {@code @Relationship} has that annotation's attributes
 * overlaid on whatever was inferred. A property whose mapping an extension
 * already owns — a vendor {@code @ManyToOne} or {@code @Column}, say — is left
 * alone. Otherwise a collection of an entity type infers a one-to-many, and a
 * single reference to an entity type infers a many-to-one.
 * </p>
 *
 * {@snippet :
 *
 * RelationshipDescriptor relationship = SourceRelationshipInferenceEngine.detect(property, owner, extensions);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SourceRelationshipInferenceEngine {

    /** Collection types whose element type carries the association. */
    private static final Set<String> COLLECTION_TYPES
        = Set.of("java.util.Set", "java.util.List", "java.util.Collection");

    /** The property holding an entity's identifier. */
    private static final String ID_PROPERTY = "id";

    /** The interface an entity declares its identifier type through. */
    private static final String IDENTIFIABLE = "dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable";

    /** The qualified name of {@code @RestrictedField}. */
    private static final String RESTRICTED_FIELD = "dev.daymor.ultimanexus.jvm.annotation.RestrictedField";

    /** The cascade operations a one-to-many infers when none were written. */
    private static final List<String> DEFAULT_ONE_TO_MANY_CASCADE = List.of("PERSIST", "MERGE");

    private SourceRelationshipInferenceEngine() {

        // Not instantiable
    }

    /**
     * Infers the property's association, when it has one.
     *
     * @param  property   the property to inspect
     * @param  owner      the type declaring the property
     * @param  extensions the registered persistence extensions
     * @return            the association, or {@code null} when the property is
     *                    not one
     */
    @Nullable
    static RelationshipDescriptor detect(
        final SourceProperty property, final SourceType owner, final EntityGenerationExtensions extensions) {

        final boolean annotated = SourceRelationshipAttributeReader.hasRelationshipAnnotation(property);

        if (!annotated && SourcePropertyAnalyzer.anyExtensionSuppresses(property, extensions)) {

            return null;
        }
        final RelationshipDescriptor detected = detectFromType(property, extensions);

        if (detected == null) {

            return null;
        }
        final RelationshipDescriptor configured;

        if (annotated) {

            configured = SourceRelationshipAttributeReader.overlay(detected, property);
        } else {

            configured = detected;
        }
        return configured.withInverseReads(inverseReads(property, owner, configured, extensions))
            .withTargetAccess(
                targetOf(property, extensions).map(target -> accessOf(target, extensions)).orElse(TargetAccess.NONE));
    }

    // A link to an owned type reads and changes that type's rows, which are narrowed by its own owner
    // column and written by its own write roles. Its owner is a relationship exactly when that property
    // resolves to another type, which is how the related entity's own metadata decides the same column.
    private static TargetAccess accessOf(final SourceType target, final EntityGenerationExtensions extensions) {

        final OwnershipConfig declared = SourceOwnershipConfigReader.read(target);
        final boolean tenantScoped = TenantScopeReader.read(target).enabled();

        if (!declared.enabled()) {

            return TargetAccess.NONE.withTenantScoped(tenantScoped);
        }

        if (declared.derived()) {

            return new TargetAccess(target.className().simpleName(), "", "",
                SourceSecurityConfigReader.writeRoles(target), true).withTenantScoped(tenantScoped);
        }
        final boolean ownerIsRelationship = target.properties()
            .stream()
            .filter(candidate -> candidate.simpleName().equals(declared.ownerProperty()))
            .anyMatch(candidate -> targetOf(candidate, extensions).isPresent());

        final boolean partyIsRelationship = target.properties()
            .stream()
            .filter(candidate -> candidate.simpleName().equals(declared.alsoReadableBy()))
            .anyMatch(candidate -> targetOf(candidate, extensions).isPresent());

        return new TargetAccess(target.className().simpleName(), declared.ownerColumn(ownerIsRelationship),
            declared.publishedColumn(), SourceSecurityConfigReader.writeRoles(target), false,
            declared.partyColumn(partyIsRelationship), tenantScoped);
    }

    /**
     * Returns the reads the related type declared on its side of this
     * relationship, when this side is the one holding the key.
     *
     * <p>
     * The key decides who can serve a read: a one-to-many's rows carry it in
     * their own column and a many-to-many's owner holds the join table, so an
     * endpoint the inverse side asked for is generated here, from the side
     * that can correlate. The inverse property is found by what it declares —
     * {@code mappedBy} naming this field — and by pointing back at this type,
     * so two types that both name a field {@code album} are never confused.
     * </p>
     *
     * @param  property     this side's property.
     * @param  owner        the type declaring it.
     * @param  relationship this side's resolved relationship.
     * @param  extensions   the registered persistence extensions.
     * @return              the inverse side's reads, or
     *                      {@link InverseReads#NONE}.
     */
    private static InverseReads inverseReads(
        final SourceProperty property, final SourceType owner, final RelationshipDescriptor relationship,
        final EntityGenerationExtensions extensions) {

        if (!holdsTheKey(relationship)) {

            return InverseReads.NONE;
        }
        return targetOf(property, extensions).flatMap(target -> declaredInverse(target, owner, property))
            .orElse(InverseReads.NONE);
    }

    private static Optional<InverseReads> declaredInverse(
        final SourceType target, final SourceType owner, final SourceProperty property) {

        for (final SourceProperty candidate: target.properties()) {

            final Optional<SourceAnnotation> declared = SourceRelationshipAttributeReader.relationship(candidate);

            if (declared.isPresent() && pointsBackAt(candidate, owner, property, declared.get())) {

                return Optional.of(readsOf(candidate.simpleName(), declared.get(), target));
            }
        }
        return Optional.empty();
    }

    private static
        InverseReads readsOf(final String fieldName, final SourceAnnotation declared, final SourceType parent) {

        final List<String> generate = declared.enumArrayValue("generate");
        ChildrenCreation creation = null;

        if (generate.contains("CREATE_WITH_CHILDREN")) {

            creation = new ChildrenCreation(fieldName,
                DtoTypologyFactory.forSource(parent, parent.packageName(), parent.simpleName()), parent.className(),
                SourceEntityTypeNameResolver.resolve(parent), restrictsWrites(parent));
        }
        ChildrenEditing editing = null;

        if (generate.contains("CHILDREN_EDITOR")) {

            editing = new ChildrenEditing(fieldName, parent.className(),
                DtoTypologyFactory.forSource(parent, parent.packageName(), parent.simpleName())
                    .domainTypeOr(parent.className()),
                identifierOf(parent).box().withoutAnnotations(), SourceEntityTypeNameResolver.resolve(parent));
        }
        return new InverseReads(fieldName, generate.contains("FIND"), generate.contains("COUNT"), creation,
            declared.stringValue("orderBy").orElse(""), editing);
    }

    // The identifier's type is the type of the property named id, and failing that the argument of Identifiable.
    private static TypeName identifierOf(final SourceType type) {

        for (final SourceProperty property: type.properties()) {

            if (ID_PROPERTY.equals(property.simpleName())) {

                return property.type().typeName();
            }
        }

        for (final SourceTypeRef iface: type.interfaces()) {

            if (iface.qualifiedName().startsWith(IDENTIFIABLE) && iface.typeArguments().size() == 1) {

                return iface.typeArguments().get(0).typeName();
            }
        }
        return ClassName.get(Object.class);
    }

    private static boolean restrictsWrites(final SourceType type) {

        return type.properties()
            .stream()
            .anyMatch(property -> property.annotations()
                .stream()
                .anyMatch(annotation -> RESTRICTED_FIELD.equals(annotation.qualifiedName())));
    }

    private static boolean holdsTheKey(final RelationshipDescriptor relationship) {

        return relationship.type() == RelationshipDescriptor.Type.MANY_TO_ONE
            || relationship.type() == RelationshipDescriptor.Type.MANY_TO_MANY && relationship.mappedBy().isEmpty();
    }

    private static boolean pointsBackAt(
        final SourceProperty candidate, final SourceType owner, final SourceProperty property,
        final SourceAnnotation declared) {

        if (!property.simpleName().equals(declared.stringValue("mappedBy").orElse(""))) {

            return false;
        }
        final SourceTypeRef type = candidate.type();

        if (!COLLECTION_TYPES.contains(type.qualifiedName()) || type.typeArguments().isEmpty()) {

            return false;
        }
        return owner.qualifiedName().equals(type.typeArguments().getFirst().qualifiedName());
    }

    static Optional<SourceType> targetOf(final SourceProperty property, final EntityGenerationExtensions extensions) {

        final Optional<SourceType> element = collectionElement(property.type(), extensions);

        if (element.isPresent()) {

            return element;
        }
        return property.type().declaration().filter(type -> SourcePropertyAnalyzer.isEntityType(type, extensions));
    }

    @Nullable
    private static RelationshipDescriptor detectFromType(
        final SourceProperty property, final EntityGenerationExtensions extensions) {

        final String fieldName = property.simpleName();
        final Optional<SourceType> element = collectionElement(property.type(), extensions);

        if (element.isPresent()) {

            return buildOneToMany(element.get(), fieldName, extensions);
        }
        return targetOf(property, extensions).map(type -> buildManyToOne(type, fieldName, extensions)).orElse(null);
    }

    private static Optional<SourceType> collectionElement(
        final SourceTypeRef typeRef, final EntityGenerationExtensions extensions) {

        if (!COLLECTION_TYPES.contains(typeRef.qualifiedName()) || typeRef.typeArguments().isEmpty()) {

            return Optional.empty();
        }
        return typeRef.typeArguments()
            .getFirst()
            .declaration()
            .filter(type -> SourcePropertyAnalyzer.isEntityType(type, extensions));
    }

    // Resolved through the resolver the target's own controller mapping uses, so a URL built from the
    // relationship points at the collection the target is actually served under.
    private static String restPathOf(final SourceType target) {

        return RestPathResolver.resolve(target, target.className().simpleName());
    }

    private static RelationshipDescriptor buildOneToMany(
        final SourceType target, final String fieldName, final EntityGenerationExtensions extensions) {

        return new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.ONE_TO_MANY, SourceEntityTypeNameResolver.resolve(target),
                target.className(), SourceEntityTypeNameResolver.resolveEntityMapper(target),
                SourceEntityTypeNameResolver.resolveDomainType(target), InverseReads.NONE, restPathOf(target)),
            new RelationshipMapping(false, "", fieldName, SourceEntityFlagReader.isSoftDeleteOnTarget(target),
                SourceEntityFlagReader.isVersionedOnTarget(target), VersionedReach.of(target, extensions),
                SourceEntityFlagReader.isFilterableOnTarget(target)),
            new RelationshipPersistence(false, DEFAULT_ONE_TO_MANY_CASCADE, "", false), RelationshipCodegen.NONE);
    }

    private static RelationshipDescriptor buildManyToOne(
        final SourceType target, final String fieldName, final EntityGenerationExtensions extensions) {

        return new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, SourceEntityTypeNameResolver.resolve(target),
                target.className(), SourceEntityTypeNameResolver.resolveEntityMapper(target),
                SourceEntityTypeNameResolver.resolveDomainType(target), InverseReads.NONE, restPathOf(target)),
            new RelationshipMapping(false, "", fieldName, SourceEntityFlagReader.isSoftDeleteOnTarget(target),
                SourceEntityFlagReader.isVersionedOnTarget(target), VersionedReach.of(target, extensions),
                SourceEntityFlagReader.isFilterableOnTarget(target)),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
    }
}

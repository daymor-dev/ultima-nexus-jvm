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
import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadataBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;

/**
 * The entity fixtures the R2DBC adapter-generator suites share.
 *
 * <p>
 * Extracted so the ownership tests can live in their own class without a second copy of the
 * metadata builders: two copies would drift, and a fixture that no longer matches the one the
 * other suite uses makes the two suites disagree about what the generator was given.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
final class R2dbcAdapterFixtures {

    /** Source package of the showcase entity. */
    static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    static final String ENTITY_NAME = "Account";

    /** The name of the reference property. */
    static final String REFERENCE = "reference";

    /** The related entity a to-one reference points at. */
    static final String OWNER_ENTITY = "OwnerEntity";

    /** The generated entity simple name. */
    static final String ENTITY_SIMPLE = "AccountEntity";

    /** The scalar owning property the owned fixture declares. */
    static final String OWNER_PROPERTY = "ownerId";

    /** Canonical processor name written to {@code @Generated}. */
    static final String PROCESSOR_NAME = "test.Processor";

    /** The request path the entity is exposed at. */
    static final String PATH = "/accounts";

    /** The UUID id type the showcase entity is keyed by. */
    static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The String scalar type. */
    static final ClassName STRING_TYPE = ClassName.get("java.lang", "String");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The related entity's source simple name. */
    private static final String OWNER_SOURCE = "Owner";

    /** The related entity's property name. */
    private static final String OWNER_FIELD = "owner";

    /** The table the fixtures map the entity to. */
    private static final String TABLE = "account";

    /** The discriminator column the builder requires but the entity does not use. */
    private static final String DISCRIMINATOR = "dtype";

    private R2dbcAdapterFixtures() {

        // Not instantiable
    }

    /**
     * Renders the adapter for an entity declaring {@code @OwnedBy}.
     *
     * @return the generated sources.
     */
    static String generateOwned() {

        return render(ownedMetadata());
    }

    /**
     * Renders the adapter for an entity declaring {@code @OwnedBy} that persists only the given operations.
     *
     * @param  operations the operations the persistence layer carries.
     * @return            the generated sources.
     */
    static String generateOwned(final CrudOperationSet operations) {

        return render(ownedMetadata(operations));
    }

    /**
     * Renders the adapter for an entity declaring no ownership.
     *
     * @return the generated sources.
     */
    static String generate() {

        return render(metadata());
    }

    /**
     * Renders the adapter for a versioned entity declaring no ownership.
     *
     * @return the generated sources.
     */
    static String generateVersioned() {

        final List<PropertyDescriptor> scalars
            = List.of(new PropertyDescriptor(REFERENCE, STRING_TYPE, List.of(), false, false, false, null));

        return render(
            commonParts(scalars, PersistenceFlags.of(true, false, false)).adapterPlan(reactivePlan()).build());
    }

    /**
     * Renders the adapter for an auditable entity declaring no ownership.
     *
     * @return the generated sources.
     */
    static String generateAuditable() {

        return render(auditableMetadata(PersistenceFlags.of(false, true, false)));
    }

    /**
     * Renders the adapter for an entity that is both versioned and auditable.
     *
     * @return the generated sources.
     */
    static String generateAuditableVersioned() {

        return render(auditableMetadata(PersistenceFlags.of(true, true, false)));
    }

    /**
     * Renders the adapter for an auditable entity declaring {@code @OwnedBy}.
     *
     * @return the generated sources.
     */
    static String generateAuditableOwned() {

        final List<PropertyDescriptor> scalars
            = List.of(new PropertyDescriptor(OWNER_PROPERTY, STRING_TYPE, List.of(), false, false, false, null));

        return render(commonParts(scalars,
            PersistenceFlags.withOwnership(false, true, false,
                new OwnershipConfig(true, OWNER_PROPERTY, List.of(), true, "", "")))
            .adapterPlan(reactivePlan())
            .build());
    }

    /**
     * Renders the adapter for a soft-deleting entity that is not restorable.
     *
     * @return the generated sources.
     */
    static String generateSoftDeleted() {

        return render(softDeletedMetadata(false), Surfaces.AGGREGATED);
    }

    /**
     * Renders the adapter for a soft-deleting, restorable entity.
     *
     * @return the generated sources.
     */
    static String generateRestorable() {

        return render(softDeletedMetadata(true), Surfaces.AGGREGATED);
    }

    /**
     * Renders the adapter for a soft-deleting entity that is versioned.
     *
     * @return the generated sources.
     */
    static String generateSoftDeletedVersioned() {

        final List<PropertyDescriptor> scalars
            = List.of(new PropertyDescriptor(REFERENCE, STRING_TYPE, List.of(), false, false, false, null));

        return render(commonParts(scalars, PersistenceFlags.of(true, false, true)).adapterPlan(reactivePlan()).build());
    }

    /**
     * Renders the adapter for an entity pointing at a soft-deleting target.
     *
     * @return the generated sources.
     */
    static String generateReferencingSoftDeletedTarget() {

        final RelationshipDescriptor toOne = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, ClassName.get(PACKAGE_NAME, OWNER_ENTITY),
                ClassName.get(PACKAGE_NAME, OWNER_SOURCE)),
            new RelationshipMapping(false, "", "", true), new RelationshipPersistence(false, List.of(), "", false),
            RelationshipCodegen.NONE);
        final List<PropertyDescriptor> properties = List.of(new PropertyDescriptor(OWNER_FIELD,
            ClassName.get(PACKAGE_NAME, OWNER_ENTITY), List.of(), false, false, false, toOne));

        return render(commonParts(properties).adapterPlan(reactivePlan()).build());
    }

    /**
     * Builds the metadata for a soft-deleting entity.
     *
     * @param  restorable whether it is declared {@code @Persistence(restorable = true)}.
     * @return            the entity metadata.
     */
    static EntityMetadata softDeletedMetadata(final boolean restorable) {

        final List<PropertyDescriptor> scalars
            = List.of(new PropertyDescriptor(REFERENCE, STRING_TYPE, List.of(), false, false, false, null));
        final PersistenceConfig config = new PersistenceConfig(false, false, false, List.of(), List.of(), restorable,
            PersistenceConfig.EMPTY.tableShape());

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(scalars, List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence(TABLE, SourceKind.RECORD, PersistenceFlags.of(false, false, true),
                new InheritanceInfo(INHERITANCE_NONE, DISCRIMINATOR, ""), config)
            .adapterPlan(reactivePlan())
            .build();
    }

    /**
     * Builds the metadata for a soft-deleting entity that is also owned, a combination the reactive adapter refuses.
     *
     * @return the entity metadata.
     */
    static EntityMetadata ownedSoftDeletedMetadata() {

        return ownedSoftDeletedMetadata(false);
    }

    /**
     * Builds the metadata for a soft-deleting entity that is also owned, optionally restorable.
     *
     * @param  restorable whether it is declared {@code @Persistence(restorable = true)}.
     * @return            the entity metadata.
     */
    static EntityMetadata ownedSoftDeletedMetadata(final boolean restorable) {

        final List<PropertyDescriptor> scalars
            = List.of(new PropertyDescriptor(OWNER_PROPERTY, STRING_TYPE, List.of(), false, false, false, null));
        final PersistenceConfig config = new PersistenceConfig(false, false, false, List.of(), List.of(), restorable,
            PersistenceConfig.EMPTY.tableShape());

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(scalars, List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence(TABLE, SourceKind.RECORD,
                PersistenceFlags.withOwnership(false, false, true,
                    new OwnershipConfig(true, OWNER_PROPERTY, List.of(), true, "", "")),
                new InheritanceInfo(INHERITANCE_NONE, DISCRIMINATOR, ""), config)
            .adapterPlan(reactivePlan())
            .build();
    }

    /**
     * Renders the adapter for an entity declaring no ownership, with the grouped
     * aggregate surface enabled.
     *
     * @return the generated sources.
     */
    static String generateAggregated() {

        return render(metadata(), Surfaces.AGGREGATED);
    }

    /**
     * Renders the adapter for an entity declaring {@code @OwnedBy}, with the grouped
     * aggregate surface enabled.
     *
     * @return the generated sources.
     */
    static String generateOwnedAggregated() {

        return render(ownedMetadata(), Surfaces.AGGREGATED);
    }

    /**
     * Renders the adapter for an entity holding a to-one reference.
     *
     * @return the generated sources.
     */
    static String generateWithReference() {

        return render(metadataWithReference());
    }

    /**
     * Renders the adapter for an entity holding two to-one references.
     *
     * @return the generated source.
     */
    static String generateWithTwoReferences() {

        final ClassName artworkEntity = ClassName.get(PACKAGE_NAME, "ArtworkEntity");
        final RelationshipDescriptor artwork = RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE,
            artworkEntity, ClassName.get(PACKAGE_NAME, "Artwork"), "");
        final List<PropertyDescriptor> properties = new ArrayList<>(metadataWithReference().properties());
        properties.add(new PropertyDescriptor("coverArt", artworkEntity, List.of(), false, false, false, artwork));

        return render(commonParts(properties).adapterPlan(reactivePlan()).build());
    }

    /**
     * Builds the metadata for an entity looked up by a business key.
     *
     * @param  owned whether it also declares {@code @OwnedBy}.
     * @param  key   the business key.
     * @return       the entity metadata.
     */
    static EntityMetadata keyedMetadata(final boolean owned, final BusinessKeyField key) {

        final List<PropertyDescriptor> scalars
            = List.of(new PropertyDescriptor(REFERENCE, STRING_TYPE, List.of(), false, false, false, null),
                new PropertyDescriptor(OWNER_PROPERTY, STRING_TYPE, List.of(), false, false, false, null));
        final PersistenceFlags flags;

        if (owned) {

            flags = PersistenceFlags.withOwnership(false, false, false,
                new OwnershipConfig(true, OWNER_PROPERTY, List.of(), true, "", ""));
        } else {

            flags = PersistenceFlags.NONE;
        }
        return commonParts(scalars, flags).adapterPlan(reactivePlan()).businessKey(key).build();
    }

    /**
     * Builds the metadata for an entity declaring {@code @OwnedBy}.
     *
     * @return the entity metadata.
     */
    static EntityMetadata ownedMetadata() {

        return ownedMetadata(CrudOperationSet.all());
    }

    private static EntityMetadata ownedMetadata(final CrudOperationSet operations) {

        final List<PropertyDescriptor> scalars
            = List.of(new PropertyDescriptor(OWNER_PROPERTY, STRING_TYPE, List.of(), false, false, false, null));

        return commonParts(scalars,
            PersistenceFlags.withOwnership(false, false, false,
                new OwnershipConfig(true, OWNER_PROPERTY, List.of(), true, "", "")))
            .api(operations, PATH)
            .adapterPlan(reactivePlan())
            .build();
    }

    private static String render(final EntityMetadata metadata) {

        return render(metadata, Surfaces.FILTERED);
    }

    private static String render(final EntityMetadata metadata, final Surfaces surfaces) {

        final List<JavaFile> files
            = new R2dbcOutputAdapterGenerator(metadata, PROCESSOR_NAME, true, true, surfaces == Surfaces.AGGREGATED)
                .generate();
        final StringBuilder sources = new StringBuilder();

        for (final JavaFile file: files) {

            sources.append(file.toString());
        }

        return sources.toString();
    }

    private static AdapterPlan reactivePlan() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.R2DBC),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
    }

    private static EntityMetadata auditableMetadata(final PersistenceFlags flags) {

        final List<PropertyDescriptor> scalars
            = List.of(new PropertyDescriptor(REFERENCE, STRING_TYPE, List.of(), false, false, false, null));

        return commonParts(scalars, flags).adapterPlan(reactivePlan()).build();
    }

    private static EntityMetadata metadataWithReference() {

        final RelationshipDescriptor toOne = RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE,
            ClassName.get(PACKAGE_NAME, OWNER_ENTITY), ClassName.get(PACKAGE_NAME, OWNER_SOURCE), "");
        final List<PropertyDescriptor> properties = List.of(new PropertyDescriptor(OWNER_FIELD,
            ClassName.get(PACKAGE_NAME, OWNER_ENTITY), List.of(), false, false, false, toOne));

        return commonParts(properties).adapterPlan(reactivePlan()).build();
    }

    /**
     * Builds the metadata for an entity declaring no ownership.
     *
     * @return the entity metadata.
     */
    static EntityMetadata plainMetadata() {

        return metadata();
    }

    private static EntityMetadata metadata() {

        final List<PropertyDescriptor> scalars
            = List.of(new PropertyDescriptor(REFERENCE, STRING_TYPE, List.of(), false, false, false, null));

        return commonParts(scalars).adapterPlan(reactivePlan()).build();
    }

    private static EntityMetadataBuilder commonParts(final List<PropertyDescriptor> scalars) {

        return commonParts(scalars, PersistenceFlags.NONE);
    }

    private static
        EntityMetadataBuilder commonParts(final List<PropertyDescriptor> scalars, final PersistenceFlags flags) {

        final TypeName idType = UUID_TYPE;

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(idType, idType)
            .propertyCatalog(scalars, List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence(TABLE, SourceKind.RECORD, flags, new InheritanceInfo(INHERITANCE_NONE, DISCRIMINATOR, ""),
                PersistenceConfig.EMPTY);
    }

    /** The read surfaces a fixture renders the adapter with. */
    private enum Surfaces {

        /** Filtered find and count only. */
        FILTERED,

        /** Filtered find and count, plus the grouped aggregate. */
        AGGREGATED
    }
}

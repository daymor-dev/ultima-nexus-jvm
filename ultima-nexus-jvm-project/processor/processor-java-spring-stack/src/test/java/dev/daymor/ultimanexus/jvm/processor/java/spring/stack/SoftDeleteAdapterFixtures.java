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

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;

/**
 * The entity fixtures the JDBC and jOOQ soft-delete suites share: one {@code Account} that soft-deletes, varying only
 * in whether it is restorable, versioned, owned or mapped to a distinct domain model.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
final class SoftDeleteAdapterFixtures {

    /** Canonical processor name written to {@code @Generated}. */
    static final String PROCESSOR_NAME = "test.Processor";

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Account";

    /** The scalar owning property the owned fixture declares. */
    private static final String OWNER_PROPERTY = "owner";

    /** The String scalar type. */
    private static final ClassName STRING_TYPE = ClassName.get("java.lang", "String");

    /** The UUID id type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    private SoftDeleteAdapterFixtures() {

        // Not instantiable
    }

    /**
     * Builds the metadata of an unowned, unversioned entity that soft-deletes.
     *
     * @param  store      the output adapter storing the entity.
     * @param  restorable whether it is declared {@code @Persistence(restorable = true)}.
     * @return            the entity metadata.
     */
    static EntityMetadata softDeleting(final OutputAdapterKind store, final boolean restorable) {

        return build(store, PersistenceFlags.of(false, false, true), restorable, DtoTypology.SAME);
    }

    /**
     * Builds the metadata of an entity that does not soft-delete.
     *
     * @param  store the output adapter storing the entity.
     * @return       the entity metadata.
     */
    static EntityMetadata hardDeleting(final OutputAdapterKind store) {

        return build(store, PersistenceFlags.NONE, false, DtoTypology.SAME);
    }

    /**
     * Builds the metadata of a versioned entity that soft-deletes.
     *
     * @param  store      the output adapter storing the entity.
     * @param  restorable whether it is declared restorable.
     * @return            the entity metadata.
     */
    static EntityMetadata softDeletingVersioned(final OutputAdapterKind store, final boolean restorable) {

        return build(store, PersistenceFlags.of(true, false, true), restorable, DtoTypology.SAME);
    }

    /**
     * Builds the metadata of a versioned entity that does not soft-delete.
     *
     * @param  store the output adapter storing the entity.
     * @return       the entity metadata.
     */
    static EntityMetadata versioned(final OutputAdapterKind store) {

        return build(store, PersistenceFlags.of(true, false, false), false, DtoTypology.SAME);
    }

    /**
     * Builds the metadata of an entity that soft-deletes and is exposed through a distinct domain model.
     *
     * @param  store      the output adapter storing the entity.
     * @param  restorable whether it is declared restorable.
     * @return            the entity metadata.
     */
    static EntityMetadata softDeletingMapped(final OutputAdapterKind store, final boolean restorable) {

        return build(store, PersistenceFlags.of(false, false, true), restorable, mapped());
    }

    static EntityMetadata auditable(final OutputAdapterKind store) {

        return build(store, PersistenceFlags.of(false, true, false), false, DtoTypology.SAME);
    }

    static EntityMetadata versionedMapped(final OutputAdapterKind store) {

        return build(store, PersistenceFlags.of(true, false, false), false, mapped());
    }

    static EntityMetadata auditableMapped(final OutputAdapterKind store) {

        return build(store, PersistenceFlags.of(false, true, false), false, mapped());
    }

    static EntityMetadata versionedAuditableMapped(final OutputAdapterKind store) {

        return build(store, PersistenceFlags.of(true, true, false), false, mapped());
    }

    static EntityMetadata plainMapped(final OutputAdapterKind store) {

        return build(store, PersistenceFlags.NONE, false, mapped());
    }

    private static DtoTypology mapped() {

        return DtoTypology.single(ClassName.get(PACKAGE_NAME, "AccountDto"), ClassName.get(PACKAGE_NAME, ENTITY_NAME),
            ClassName.get(PACKAGE_NAME, "AccountDtoMapper"), ClassName.get(PACKAGE_NAME, "AccountEntityMapper"));
    }

    /**
     * Builds the metadata of an entity that soft-deletes and is also owned.
     *
     * @param  store the output adapter storing the entity.
     * @return       the entity metadata.
     */
    static EntityMetadata softDeletingOwned(final OutputAdapterKind store) {

        return build(store, PersistenceFlags.withOwnership(false, false, true,
            new OwnershipConfig(true, OWNER_PROPERTY, List.of(), true, "", "")), false, DtoTypology.SAME);
    }

    static EntityMetadata tenantScoped(final OutputAdapterKind store, final boolean softDelete, final boolean owned) {

        final OwnershipConfig ownership;

        if (owned) {

            ownership = new OwnershipConfig(true, OWNER_PROPERTY, List.of(), true, "", "");
        } else {

            ownership = OwnershipConfig.none();
        }
        return build(store, new PersistenceFlags(false, false, softDelete,
            TenantScope.of(true, TenantStrategyKind.ROW_LEVEL), ownership), false, DtoTypology.SAME);
    }

    /**
     * Builds the metadata of an unowned tenant-scoped entity under a given strategy and offering given operations.
     *
     * @param  store      the output adapter storing the entity.
     * @param  strategy   the tenant strategy.
     * @param  operations the operations the entity offers.
     * @return            the entity metadata.
     */
    static EntityMetadata tenantScoped(
        final OutputAdapterKind store, final TenantStrategyKind strategy, final CrudOperationSet operations) {

        return build(store,
            new PersistenceFlags(false, false, false, TenantScope.of(true, strategy), OwnershipConfig.none()), false,
            DtoTypology.SAME, List.of(), operations);
    }

    /**
     * Builds the metadata of an unowned entity declaring the given relationships.
     *
     * @param  store         the output adapter storing the entity.
     * @param  relationships the relationship properties it declares.
     * @return               the entity metadata.
     */
    static EntityMetadata relating(final OutputAdapterKind store, final List<PropertyDescriptor> relationships) {

        return build(store, PersistenceFlags.NONE, false, DtoTypology.SAME, relationships);
    }

    /**
     * Builds the metadata of an entity looked up by a business key, in the variations of the other fixtures.
     *
     * @param  store    the output adapter storing the entity.
     * @param  flags    the persistence flags: soft delete, versioning, tenancy and ownership.
     * @param  key      the business key.
     * @param  typology the DTO topology.
     * @return          the entity metadata.
     */
    static EntityMetadata keyed(
        final OutputAdapterKind store, final PersistenceFlags flags, final BusinessKeyField key,
        final DtoTypology typology) {

        return build(store, flags, false, typology, List.of(), CrudOperationSet.all(), key);
    }

    static EntityMetadata referencingTenantScoped(final OutputAdapterKind store) {

        final ClassName branchType = ClassName.get(PACKAGE_NAME, "Branch");
        final RelationshipDescriptor branch
            = RelationshipDescriptor
                .simple(RelationshipDescriptor.Type.MANY_TO_ONE, ClassName.get(PACKAGE_NAME, "BranchEntity"),
                    branchType, "")
                .withTargetAccess(TargetAccess.NONE.withTenantScoped(true));
        final PropertyDescriptor reference
            = new PropertyDescriptor("branch", branchType, List.of(), false, false, false, branch);

        return build(store, PersistenceFlags.NONE, false, DtoTypology.SAME, List.of(reference));
    }

    private static EntityMetadata build(
        final OutputAdapterKind store, final PersistenceFlags flags, final boolean restorable,
        final DtoTypology typology) {

        return build(store, flags, restorable, typology, List.of());
    }

    private static EntityMetadata build(
        final OutputAdapterKind store, final PersistenceFlags flags, final boolean restorable,
        final DtoTypology typology, final List<PropertyDescriptor> references) {

        return build(store, flags, restorable, typology, references, CrudOperationSet.all());
    }

    private static EntityMetadata build(
        final OutputAdapterKind store, final PersistenceFlags flags, final boolean restorable,
        final DtoTypology typology, final List<PropertyDescriptor> references, final CrudOperationSet operations) {

        return build(store, flags, restorable, typology, references, operations, BusinessKeyField.NONE);
    }

    private static EntityMetadata build(
        final OutputAdapterKind store, final PersistenceFlags flags, final boolean restorable,
        final DtoTypology typology, final List<PropertyDescriptor> references, final CrudOperationSet operations,
        final BusinessKeyField key) {

        final List<PropertyDescriptor> properties = new ArrayList<>(
            List.of(new PropertyDescriptor("reference", STRING_TYPE, List.of(), false, false, false, null),
                new PropertyDescriptor(OWNER_PROPERTY, STRING_TYPE, List.of(), false, false, false, null)));
        properties.addAll(references);
        final PersistenceConfig config = new PersistenceConfig(false, false, false, List.of(), List.of(), restorable,
            PersistenceConfig.EMPTY.tableShape());

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "AccountEntity"), typology)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(operations, "/accounts")
            .persistence("account", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""), config)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(store),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null))
            .businessKey(key)
            .build();
    }
}

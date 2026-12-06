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
import java.util.Locale;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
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

/**
 * The entity fixtures the JDBC and jOOQ ownership suites share: one owned and
 * one unowned {@code Account}, differing only in the declaration.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class OwnershipAdapterFixtures {

    /** Canonical processor name written to {@code @Generated}. */
    static final String PROCESSOR_NAME = "test.Processor";

    /** The scalar owning property the owned fixture declares. */
    static final String OWNER_PROPERTY = "owner";

    /** The closing line of an emitted block inside a method body. */
    static final String BLOCK_END = "        }";

    /** The closing line of an emitted method. */
    static final String METHOD_END = "    }";

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Account";

    /** The String scalar type. */
    private static final ClassName STRING_TYPE = ClassName.get("java.lang", "String");

    private OwnershipAdapterFixtures() {

        // Not instantiable
    }

    /**
     * Builds the metadata of an entity declaring {@code @OwnedBy("owner")},
     * stored by the given adapter.
     *
     * @param  store the output adapter storing the entity.
     * @return       the entity metadata.
     */
    static EntityMetadata ownedMetadata(final OutputAdapterKind store) {

        return build(store, new OwnershipConfig(true, OWNER_PROPERTY, List.of(), true, "", ""));
    }

    /**
     * Builds the metadata of an entity declaring {@code @OwnedBy("owner")}, stored by the given adapter and
     * declaring exactly the given operations.
     *
     * @param  store      the output adapter storing the entity.
     * @param  operations the operations the entity declares.
     * @return            the entity metadata.
     */
    static EntityMetadata ownedMetadata(final OutputAdapterKind store, final CrudOperationSet operations) {

        return build(store, new OwnershipConfig(true, OWNER_PROPERTY, List.of(), true, "", ""), List.of(), operations,
            mappedTypology());
    }

    /**
     * Builds the metadata of the owned entity with to-one relationships to the given owned
     * entities, named after each target in lower case.
     *
     * @param  store   the output adapter storing the entity.
     * @param  targets the simple names of the owned entities the relationships point at.
     * @return         the entity metadata.
     */
    static EntityMetadata ownedMetadataReferencing(final OutputAdapterKind store, final String... targets) {

        final List<PropertyDescriptor> relationships = new ArrayList<>();

        for (final String target: targets) {

            relationships.add(toOneProperty(target));
        }
        return build(store, new OwnershipConfig(true, OWNER_PROPERTY, List.of(), true, "", ""), relationships);
    }

    /**
     * Builds the metadata of the same entity declaring no ownership.
     *
     * @param  store the output adapter storing the entity.
     * @return       the entity metadata.
     */
    static EntityMetadata metadata(final OutputAdapterKind store) {

        return build(store, OwnershipConfig.none());
    }

    /**
     * Builds the metadata of the same entity declaring no ownership and exactly the given operations.
     *
     * @param  store      the output adapter storing the entity.
     * @param  operations the operations the entity declares.
     * @return            the entity metadata.
     */
    static EntityMetadata metadata(final OutputAdapterKind store, final CrudOperationSet operations) {

        return build(store, OwnershipConfig.none(), List.of(), operations, mappedTypology());
    }

    /**
     * Joins emitted source lines as the generator writes them, one per line,
     * so an expected method body reads line by line in the test.
     *
     * @param  lines the expected lines, indentation included.
     * @return       the lines joined by newlines.
     */
    static String body(final String... lines) {

        return String.join("\n", lines);
    }

    private static PropertyDescriptor toOneProperty(final String target) {

        final ClassName entity = ClassName.get(PACKAGE_NAME, target + "Entity");
        final RelationshipDescriptor relationship = RelationshipDescriptor
            .simple(RelationshipDescriptor.Type.MANY_TO_ONE, entity, ClassName.get(PACKAGE_NAME, target), "")
            .withTargetAccess(new TargetAccess(target, OWNER_PROPERTY, "", List.of(), false));

        return new PropertyDescriptor(target.toLowerCase(Locale.ROOT), entity, List.of(), false, false, false,
            relationship);
    }

    private static EntityMetadata build(final OutputAdapterKind store, final OwnershipConfig ownership) {

        return build(store, ownership, List.of());
    }

    private static EntityMetadata build(
        final OutputAdapterKind store, final OwnershipConfig ownership, final List<PropertyDescriptor> relationships) {

        return build(store, ownership, relationships, CrudOperationSet.all(), DtoTypology.SAME);
    }

    // A JPA entity that is its own domain type is refused when owned (its repository would serve every row by id),

    private static EntityMetadata build(
        final OutputAdapterKind store, final OwnershipConfig ownership, final List<PropertyDescriptor> relationships,
        final CrudOperationSet operations, final DtoTypology typology) {

        final ClassName uuid = ClassName.get("java.util", "UUID");
        final List<PropertyDescriptor> properties = new ArrayList<>(
            List.of(new PropertyDescriptor("reference", STRING_TYPE, List.of(), false, false, false, null),
                new PropertyDescriptor(OWNER_PROPERTY, STRING_TYPE, List.of(), false, false, false, null)));

        properties.addAll(relationships);

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "AccountEntity"), typology)
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(properties, List.of())
            .api(operations, "/accounts")
            .persistence("account", SourceKind.RECORD, PersistenceFlags.withOwnership(false, false, false, ownership),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(store),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null))
            .build();
    }

    // so the suites that need a JPA persistence adapter declare the generated DTO the real declaration carries.
    private static DtoTypology mappedTypology() {

        return DtoTypology.single(ClassName.get(PACKAGE_NAME, "AccountDto"), ClassName.get(PACKAGE_NAME, ENTITY_NAME),
            ClassName.get(PACKAGE_NAME, "AccountDtoMapper"), ClassName.get(PACKAGE_NAME, "AccountEntityMapper"));
    }
}

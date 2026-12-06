/*
 * Copyright (C) 2026 daymor.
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
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;

/**
 * The entity a frontend generator test renders: one text field, every CRUD operation, rendered on Vaadin and
 * htmx over the binding the test names.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendGeneratorFixtures {

    /** The entity package. */
    static final String PACKAGE_NAME = "com.example.parcel";

    /** The entity simple name. */
    static final String ENTITY_NAME = "Parcel";

    /** The entity's REST path. */
    static final String REST_PATH = "/parcels";

    /** The processor name stamped on the output. */
    static final String PROCESSOR = "proc.Name";

    /** The service-bound data access. */
    static final String SERVICE = "SERVICE";

    /** The client-bound data access. */
    static final String CLIENT = "CLIENT";

    private FrontendGeneratorFixtures() {

        // Not instantiable
    }

    /**
     * The entity, bound to the service or the typed client.
     *
     * @param  dataAccess {@link #SERVICE} or {@link #CLIENT}.
     * @return            the entity metadata.
     */
    static EntityMetadata metadata(final String dataAccess) {

        return metadata(dataAccess, List.of());
    }

    /**
     * The entity with more properties beside its text field, bound to the service or the typed client.
     *
     * @param  dataAccess {@link #SERVICE} or {@link #CLIENT}.
     * @param  extra      the properties declared after the text field.
     * @return            the entity metadata.
     */
    static EntityMetadata metadata(final String dataAccess, final List<PropertyDescriptor> extra) {

        return metadataWith(dataAccess, extra, PersistenceFlags.NONE);
    }

    /**
     * The entity, its rows owned by the subject named in its {@code owner} property, bound to the service or the
     * typed client.
     *
     * @param  dataAccess {@link #SERVICE} or {@link #CLIENT}.
     * @return            the entity metadata.
     */
    static EntityMetadata ownedMetadata(final String dataAccess) {

        return metadataWith(dataAccess, List.of(), PersistenceFlags.withOwnership(false, false, false,
            new OwnershipConfig(true, "owner", List.of(), true, "", "")));
    }

    /**
     * The entity, its rows confined to the caller's tenant and owned by nobody, bound to the service or the typed
     * client.
     *
     * @param  dataAccess {@link #SERVICE} or {@link #CLIENT}.
     * @return            the entity metadata.
     */
    static EntityMetadata tenantMetadata(final String dataAccess) {

        return metadataWith(dataAccess, List.of(), new PersistenceFlags(false, false, false,
            TenantScope.of(true, TenantStrategyKind.ROW_LEVEL), OwnershipConfig.none()));
    }

    private static EntityMetadata metadataWith(
        final String dataAccess, final List<PropertyDescriptor> extra, final PersistenceFlags flags) {

        final FrontendDirective directive
            = FrontendDirective.of("", dataAccess, List.of("vaadin", "htmx"), false, false);
        final AdapterPlan adapterPlan = new AdapterPlan(Set.of(InputAdapterKind.REST), Set.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, directive);
        final TypeName uuid = ClassName.get(UUID.class);

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(properties(extra), List.of())
            .api(CrudOperationSet.all(), REST_PATH)
            .persistence("parcel", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(adapterPlan)
            .build();
    }

    private static List<PropertyDescriptor> properties(final List<PropertyDescriptor> extra) {

        final List<PropertyDescriptor> all = new ArrayList<>();

        all.add(new PropertyDescriptor("label", ClassName.get(String.class), List.of(), false, false, false, null));
        all.addAll(extra);
        return all;
    }
}

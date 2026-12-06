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

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadataBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceDtoContextReader;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

/**
 * The entities the {@link EntityChecks} tests run through the pipeline: one plain declaration, resolved on a chosen
 * store, which a test then decorates with the annotation it refuses.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class CheckFixtures {

    /** The package every framework annotation lives in. */
    static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation.";

    /** The package of the fixture entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** The one property of the fixture entity. */
    private static final String CODE = "code";

    /** The simple name of the fixture entity. */
    private static final String ENTITY_NAME = "Voucher";

    private CheckFixtures() {

        // Not instantiable
    }

    /**
     * Returns a plain record declaration with one {@code code} property.
     *
     * @return the declaration.
     */
    static FakeSourceType voucher() {

        return FakeSourceType.of(PACKAGE_NAME + '.' + ENTITY_NAME, SourceShape.RECORD, List.of(CODE), List.of());
    }

    /**
     * Returns a framework annotation by simple name.
     *
     * @param  simpleName the annotation's simple name.
     * @return            the annotation.
     */
    static FakeSourceAnnotation annotation(final String simpleName) {

        return FakeSourceAnnotation.of(ANNOTATION_PACKAGE + simpleName);
    }

    /**
     * Returns the metadata of the plain declaration, exposed over REST and stored through the given store.
     *
     * @param  output the store.
     * @return        the metadata.
     */
    static EntityMetadata metadataOn(final OutputAdapterKind output) {

        return metadata(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(output)), PersistenceFlags.NONE);
    }

    /**
     * Returns the metadata of the plain declaration with the given adapters and flags.
     *
     * @param  plan  the adapters.
     * @param  flags the row-level capabilities.
     * @return       the metadata.
     */
    static EntityMetadata metadata(final AdapterPlan plan, final PersistenceFlags flags) {

        return builder(plan, flags).build();
    }

    /**
     * Returns the metadata of the declaration exposed over REST and as a change feed, stored through JPA, with the
     * DTO context the declaration's own annotations resolve to.
     *
     * @param  type the declaration.
     * @return      the metadata.
     */
    static EntityMetadata streamed(final FakeSourceType type) {

        return builder(new AdapterPlan(EnumSet.of(InputAdapterKind.REST, InputAdapterKind.STREAM),
            EnumSet.of(OutputAdapterKind.JPA)), PersistenceFlags.NONE)
            .dtoContext(SourceDtoContextReader.read(type, new FakeSourceEnvironment()))
            .build();
    }

    /**
     * Returns the business key of a declaration that declares none.
     *
     * @return the empty business key.
     */
    static BusinessKeyConfig noBusinessKey() {

        return new BusinessKeyConfig(List.of(), false);
    }

    /**
     * Returns the surfaces of a declaration that declares no query, bulk or history surface.
     *
     * @return the disabled surfaces.
     */
    static StackPreconditions.Surfaces noSurfaces() {

        return new StackPreconditions.Surfaces(QueryConfig.disabled(), BulkConfig.disabled(), HistoryConfig.disabled());
    }

    private static EntityMetadataBuilder builder(final AdapterPlan plan, final PersistenceFlags flags) {

        final TypeName uuid = ClassName.get("java.util", "UUID");
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(List.of(new PropertyDescriptor(CODE, ClassName.get("java.lang", "String"), List.of(),
                false, false, false, null)), List.of())
            .api(CrudOperationSet.all(), "/vouchers")
            .persistence("voucher", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan);
    }

    /**
     * Returns the flags of an entity owned through the given property.
     *
     * @param  owner the owner property.
     * @return       the flags.
     */
    static PersistenceFlags ownedBy(final String owner) {

        return new PersistenceFlags(false, false, false, TenantScope.NONE,
            new OwnershipConfig(true, owner, List.of(), true, "", "", "", List.of()));
    }

    /**
     * Returns the entity as a front end hands it to the pipeline, with no stack surface declared.
     *
     * @param  frontEnd the front end.
     * @param  type     the declaration.
     * @param  metadata the resolved metadata.
     * @return          the checked entity.
     */
    static
        CheckedEntity checked(final StackFrontEnd frontEnd, final FakeSourceType type, final EntityMetadata metadata) {

        return CheckedEntity.withoutStack(frontEnd, type, metadata, metadata.properties(), noBusinessKey());
    }
}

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

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PatchInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.ratelimit.RateLimitConfig;

/**
 * The showcase entity the reactive controller generator tests generate from.
 *
 * <p>
 * An R2DBC-backed {@code Account} keyed by {@code UUID}, exposed over reactive
 * REST at {@code /accounts} with every CRUD operation, so each test varies only
 * the aspect it asserts.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveControllerFixtures {

    /** Canonical processor name written to {@code @Generated}. */
    static final String PROCESSOR_NAME = "test.Processor";

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Account";

    /** The request path the entity is exposed at. */
    private static final String PATH = "/accounts";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The String scalar type. */
    private static final ClassName STRING_TYPE = ClassName.get("java.lang", "String");

    private ReactiveControllerFixtures() {

        // Not instantiable
    }

    /**
     * Returns the showcase entity's metadata.
     *
     * @param  typology   the DTO topology the entity declares.
     * @param  dtoContext the DTO context carrying the security and validation settings.
     * @param  rateLimit  the entity's rate-limit policy.
     * @return            the metadata.
     */
    static EntityMetadata metadata(
        final DtoTypology typology, final DtoContext dtoContext, final RateLimitConfig rateLimit) {

        return metadata(typology, dtoContext, rateLimit, PersistenceFlags.NONE);
    }

    static EntityMetadata metadata(
        final DtoTypology typology, final DtoContext dtoContext, final RateLimitConfig rateLimit,
        final PersistenceFlags flags) {

        return metadata(typology, dtoContext, rateLimit, flags, ApiMetaConfig.disabled());
    }

    /**
     * Returns the showcase entity's metadata with the given {@code @ApiMeta}.
     *
     * @param  typology   the DTO topology the entity declares.
     * @param  dtoContext the DTO context carrying the security and validation settings.
     * @param  rateLimit  the entity's rate-limit policy.
     * @param  flags      the persistence flags (ownership, soft delete).
     * @param  apiMeta    the entity's resolved {@code @ApiMeta}.
     * @return            the metadata.
     */
    static EntityMetadata metadata(
        final DtoTypology typology, final DtoContext dtoContext, final RateLimitConfig rateLimit,
        final PersistenceFlags flags, final ApiMetaConfig apiMeta) {

        final AdapterPlan plan
            = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
        final List<PropertyDescriptor> scalars
            = List.of(new PropertyDescriptor("reference", STRING_TYPE, List.of(), false, false, false, null));
        final TypeName idType = UUID_TYPE;
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "AccountEntity"), typology)
            .idTypeInfo(idType, idType)
            .propertyCatalog(scalars, List.of())
            .api(CrudOperationSet.all(), PATH, PatchInfo.defaults(), apiMeta, rateLimit)
            .persistence("account", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .dtoContext(dtoContext)
            .adapterPlan(plan)
            .build();
    }

    /**
     * Generates the controller of the given metadata, whitespace collapsed.
     *
     * <p>
     * JavaPoet wraps a long annotation or parameter list at an arbitrary
     * column, so generated code is compared on one line.
     * </p>
     *
     * @param  metadata the entity metadata.
     * @return          the generated source on one line.
     */
    static String generateCollapsed(final EntityMetadata metadata) {

        return new ReactiveControllerClassGenerator(metadata, PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, false, false)).generate()
            .toString()
            .replaceAll("\\s+", " ");
    }
}

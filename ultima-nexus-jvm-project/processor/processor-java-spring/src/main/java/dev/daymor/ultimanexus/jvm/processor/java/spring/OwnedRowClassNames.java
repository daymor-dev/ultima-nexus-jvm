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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.Map;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * The generated-code type names the owned-row code paths reference.
 *
 * <p>
 * Kept apart from {@link SpringClassNames} because they belong to one concern —
 * narrowing an owned entity's rows to the caller — and read more clearly together
 * than scattered through the general catalogue.
 * </p>
 *
 * {@snippet :
 *
 * builder.addSuperinterface(ParameterizedTypeName.get(OwnedRowClassNames.JPA_SPECIFICATION_EXECUTOR, entityType));
 * }
 *
 * @author Malcolm Rozé
 * @see    JpaOwnedRows
 * @since  0.9.0
 */
public final class OwnedRowClassNames {

    /** {@code OwnershipScope} — the rows a caller may read and write on an owned entity. */
    public static final ClassName OWNERSHIP_SCOPE = ClassName.get(Packages.CONTRACT_SECURITY, "OwnershipScope");

    /** {@code NotFoundException} — how a row outside the caller's scope is reported. */
    public static final ClassName NOT_FOUND_EXCEPTION
        = ClassName.get(Packages.APPLICATION_EXCEPTION, "NotFoundException");

    /** Spring Data JPA's {@code JpaSpecificationExecutor}, which addresses an owned row by id. */
    public static final ClassName JPA_SPECIFICATION_EXECUTOR
        = ClassName.get("org.springframework.data.jpa.repository", "JpaSpecificationExecutor");

    /** The replace service of an owned entity, which stores the row with an owner the caller may write. */
    public static final ClassName SERVICE_UPDATE_BY_ID_OWNED
        = ClassName.get(Packages.SERVICE_WRITABLE, "ServiceUpdateByIdOwned");

    /** The compare-and-set service of an owned entity, which claims the replacement for the caller. */
    public static final ClassName SERVICE_UPDATE_BY_ID_IF_OWNED
        = ClassName.get(Packages.SERVICE_WRITABLE, "ServiceUpdateByIdIfOwned");

    /** The patch service of an owned entity, which stores the row with an owner the caller may write. */
    public static final ClassName SERVICE_PATCH_BY_ID_OWNED
        = ClassName.get(Packages.SERVICE_WRITABLE, "ServicePatchByIdOwned");

    /** The bulk-create service of an owned entity, which claims every item before storing any. */
    public static final ClassName SERVICE_SAVE_ALL_OWNED = ClassName.get(Packages.SERVICE_BULK, "ServiceSaveAllOwned");

    /** The bulk-replace service of an owned entity, which refuses the request when any row is out of scope. */
    public static final ClassName SERVICE_UPDATE_ALL_OWNED
        = ClassName.get(Packages.SERVICE_BULK, "ServiceUpdateAllOwned");

    /** The bulk-patch service of an owned entity, which refuses the request when any row is out of scope. */
    public static final ClassName SERVICE_PATCH_ALL_OWNED
        = ClassName.get(Packages.SERVICE_BULK, "ServicePatchAllOwned");

    /** The bulk-delete service of an owned entity, which refuses the request when any row is out of scope. */
    public static final ClassName SERVICE_DELETE_ALL_BY_ID_OWNED
        = ClassName.get(Packages.SERVICE_BULK, "ServiceDeleteAllByIdOwned");

    /** {@code RowOwnershipViolationException} — how storing a row under a forbidden owner is refused. */
    public static final ClassName OWNERSHIP_VIOLATION
        = ClassName.get(Packages.APPLICATION_EXCEPTION, "RowOwnershipViolationException");

    /** The claims an entity with an owner of its own decides every written row against. */
    public static final ClassName SERVICE_OWNER_CLAIMS = ClassName.get(Packages.SERVICE_WRITABLE, "ServiceOwnerClaims");

    /** The claims an entity owned through a parent decides every written row against. */
    public static final ClassName SERVICE_PARENT_CLAIMS
        = ClassName.get(Packages.SERVICE_WRITABLE, "ServiceParentClaims");

    /** {@code OwnerAccessor} — reads and replaces the owner an owned model carries. */
    public static final ClassName OWNER_ACCESSOR = ClassName.get(Packages.CONTRACT_SECURITY, "OwnerAccessor");

    /** Each write service an unowned entity implements, keyed to the owner-deciding peer an owned one implements. */
    private static final Map<ClassName,
        ClassName> OWNED_PEERS = Map.of(SpringClassNames.SERVICE_SAVE, SpringClassNames.SERVICE_SAVE_OWNED,
            SpringClassNames.SERVICE_UPDATE_BY_ID, SERVICE_UPDATE_BY_ID_OWNED, SpringClassNames.SERVICE_PATCH_BY_ID,
            SERVICE_PATCH_BY_ID_OWNED, SpringClassNames.SERVICE_SAVE_ALL, SERVICE_SAVE_ALL_OWNED,
            SpringClassNames.SERVICE_UPDATE_ALL, SERVICE_UPDATE_ALL_OWNED, SpringClassNames.SERVICE_PATCH_ALL,
            SERVICE_PATCH_ALL_OWNED, SpringClassNames.SERVICE_DELETE_ALL_BY_ID, SERVICE_DELETE_ALL_BY_ID_OWNED,
            SpringClassNames.SERVICE_UPDATE_BY_ID_IF, SERVICE_UPDATE_BY_ID_IF_OWNED);

    private OwnedRowClassNames() {

        // Not instantiable
    }

    /**
     * Returns the service interface a generated service implements for one write,
     * and therefore the one a weave names in {@code Service.super.method(...)}.
     *
     * <p>
     * An owned entity implements the owner-deciding peer of every write service
     * that has one. A weave overriding the write must delegate to that peer: the
     * plain interface is then no direct superinterface of the service, so naming it
     * would not compile — and would skip the ownership decision if it did.
     * </p>
     *
     * {@snippet :
     *
     * ClassName delegate = OwnedRowClassNames.serviceOf(metadata, SpringClassNames.SERVICE_SAVE_ALL);
     * }
     *
     * @param  metadata the entity metadata.
     * @param  plain    the service interface an unowned entity implements.
     * @return          the owner-deciding peer for an owned entity, else {@code plain}.
     */
    public static ClassName serviceOf(final EntityMetadata metadata, final ClassName plain) {

        if (!metadata.owned()) {

            return plain;
        }
        return OWNED_PEERS.getOrDefault(plain, plain);
    }

    /** Package name constants, nested so the outer constants may refer to them. */
    static final class Packages {

        /** The framework's application-exception package. */
        static final String APPLICATION_EXCEPTION = "dev.daymor.ultimanexus.jvm.application.exception";

        /** The framework's security contract package. */
        static final String CONTRACT_SECURITY = "dev.daymor.ultimanexus.jvm.application.contract.security";

        /** The framework's blocking bulk-service package. */
        static final String SERVICE_BULK = "dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk";

        /** The framework's blocking writable-service package. */
        static final String SERVICE_WRITABLE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable";

        private Packages() {

            // Not instantiable
        }
    }
}

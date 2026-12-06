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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.OwnershipTestPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;

/**
 * Decides how a generated {@code {Entity}FT} authenticates, and adds the methods
 * that do it.
 *
 * <p>
 * Three questions decide this and they are independent of one another: whether the
 * entity declares roles of its own, whether anything in the application declares
 * any, and whether the entity narrows its rows to an owner. Answering them in one
 * place is what keeps the third from being forgotten — an entity declaring
 * {@code @OwnedBy} and no {@code @Secured} reached neither branch while this lived
 * inline, so its suite authenticated as nobody and read back none of the rows it
 * had just written.
 * </p>
 *
 * {@snippet :
 *
 * FtAuthenticationWiring.addTo(typeBuilder, metadata, flags, securityRoles);
 * }
 *
 * @author Malcolm Rozé
 * @see    SecuredAccessMethods
 * @since  0.9.0
 */
final class FtAuthenticationWiring {

    private FtAuthenticationWiring() {

        // Not instantiable
    }

    /**
     * Adds the authentication the entity's surface needs, and nothing more.
     *
     * <p>
     * An entity may narrow its rows without declaring a role: the framework's filter
     * chain installs itself by default and ends in {@code authenticated()}, so such a
     * suite still needs a subject — to reach the endpoint at all, and to own the rows
     * it writes and then reads back. It gets the authentication without the
     * role-assertion methods, which it has no roles to assert.
     * </p>
     *
     * @param typeBuilder   the FT class builder.
     * @param metadata      the entity metadata.
     * @param flags         the resolved surface flags.
     * @param securityRoles the round-wide resolved roles.
     */
    static void addTo(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final SecurityRolesResolver.SecurityRoles securityRoles) {

        final OwnershipTestPlan ownership = OwnershipTestPlan.resolve(metadata);

        if (flags.contract().isSecured()) {

            SecuredAccessMethods.addAll(typeBuilder, metadata, securityRoles);
        } else if (securityRoles.applicationSecured() || ownership.applies()) {

            SecuredAccessMethods.addAuthenticationOnly(typeBuilder, securityRoles, ownership);
        }
    }
}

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

package dev.daymor.ultimanexus.jvm.processor.common.openapi;

import java.util.Objects;

/**
 * Per-operation input to {@link ResponseCodeRegistry}. Bundles the
 * boolean triggers the code-generator knows about at emission time
 * into a single carrier so the registry can return the matching
 * status-code set without further plumbing.
 *
 * <p>
 * The components mirror the §7.1 SPI sketch in the OpenAPI design
 * document. They are kept boolean (not enum-flag-set) because they
 * are independent triggers — different combinations are valid and
 * the registry treats each in isolation.
 * </p>
 *
 * @param  kind                 the operation kind (drives the
 *                              success code + write-only error codes).
 * @param  hasPathId            {@code true} when the request URI
 *                              carries an entity identifier (drives
 *                              {@code 404 Not Found}).
 * @param  hasValidatedBody     {@code true} when the request body
 *                              is validated (drives {@code 400 Bad
 *                               Request} + {@code 422 Unprocessable
 *                               Entity}).
 * @param  hasEtagSupport       {@code true} when the entity has a
 *                              JPA {@code @Version} or Spring Data
 *                              {@code @LastModifiedDate} field
 *                              (drives {@code 412 Precondition
 *                               Failed} on write + the read-side
 *                              {@code 304 Not Modified}).
 * @param  securityEnabled      {@code true} when {@code @Secured}
 *                              is enabled on the entity (drives
 *                              {@code 401 Unauthorized}).
 * @param  hasRoleOrFieldGating {@code true} when the entity carries
 *                              a non-trivial role matrix, any
 *                              {@code @PreAuth} SpEL slot, or any
 *                              {@code @RestrictedField} (drives
 *                              {@code 403 Forbidden}).
 * @param  immutableEntity      {@code true} when the entity carries
 *                              {@code @Persistence(immutable=true)}.
 *                              Write methods aren't generated for
 *                              immutable entities, so this drives
 *                              the never-fires {@code 405 Method
 *                               Not Allowed} entry only for
 *                              completeness.
 * @author                      Malcolm Rozé
 * @see                         ResponseCodeRegistry
 * @since                       0.9.0
 */
public record OperationDescriptor(
    OperationKind kind, boolean hasPathId, boolean hasValidatedBody, boolean hasEtagSupport, boolean securityEnabled,
    boolean hasRoleOrFieldGating, boolean immutableEntity) {

    /**
     * Compact canonical constructor enforcing non-null
     * {@link #kind()}.
     *
     * @param kind                 the operation kind; must not be
     *                             null.
     * @param hasPathId            see record component Javadoc.
     * @param hasValidatedBody     see record component Javadoc.
     * @param hasEtagSupport       see record component Javadoc.
     * @param securityEnabled      see record component Javadoc.
     * @param hasRoleOrFieldGating see record component Javadoc.
     * @param immutableEntity      see record component Javadoc.
     */
    public OperationDescriptor {

        Objects.requireNonNull(kind, "kind");
    }
}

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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a field as a natural business key: on JPA it is mapped to Hibernate's
 * {@code @NaturalId}.
 *
 * <p>
 * Generates a {@code findByXxx} lookup through all hexagonal
 * layers and a unique constraint on the column. The lookup exists on every
 * relational store, blocking and reactive (JPA, Spring Data JDBC, jOOQ and
 * R2DBC) and on the REST, GraphQL, gRPC, command-line, messaging (request/reply), typed-client and
 * multiplatform-client surfaces; on an {@code @OwnedBy}, soft-deleting or {@code @TenantScoped}
 * entity it is confined exactly as the lookup by id, so a row the caller may
 * not read answers as an absent key does. An entity that keeps no row
 * (whose output is messaging, an HTTP client or an AI model) cannot declare one.
 * </p>
 *
 * <p>
 * On a row-level {@code @TenantScoped} entity the key is unique within its
 * tenant: the unique constraint leads with the tenant column, the key is not
 * a Hibernate natural id (Hibernate makes one unique across the whole
 * table), the lookup is a query confined to the current tenant, and
 * {@code cached = true} is a compile-time error.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * public record Company(@Nullable UUID id, @BusinessKey String email, String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Target({
    ElementType.FIELD, ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.CLASS)
public @interface BusinessKey {

    /**
     * Whether to enable Hibernate's {@code @NaturalIdCache}.
     *
     * @return true to cache natural-id lookups (default false)
     */
    boolean cached() default false;
}

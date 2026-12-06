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
 * Marks a record component as part of a composite primary key.
 *
 * <p>
 * When two or more fields carry this annotation, the framework
 * generates an {@code @Embeddable} key class and uses
 * {@code @EmbeddedId} instead of a single {@code @Id} field.
 * The generated key class includes {@code equals()},
 * {@code hashCode()}, and implements {@code Serializable}.
 * </p>
 *
 * <p>
 * <strong>Best practice (2026):</strong> prefer surrogate keys
 * (UUIDv7, TSID) over composite keys. Use composite keys only
 * for multi-tenant designs, join tables, or legacy DB
 * integration.
 * </p>
 *
 * {@snippet :
 * @GenerateEntity
 * public record TenantCompany(@CompositeKey String tenantId, @CompositeKey String companyId, String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Id
 * @since  0.9.0
 */
@Target({
    ElementType.FIELD, ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.CLASS)
public @interface CompositeKey {

    /**
     * The column order in the generated key class.
     *
     * <p>
     * When omitted, fields appear in declaration order.
     * </p>
     *
     * @return the column order (default 0 — declaration order)
     */
    int order() default 0;
}

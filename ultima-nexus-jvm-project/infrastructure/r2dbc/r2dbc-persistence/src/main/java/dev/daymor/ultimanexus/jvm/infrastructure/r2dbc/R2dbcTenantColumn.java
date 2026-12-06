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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks the property of a Spring Data R2DBC entity that holds the tenant its row belongs to.
 *
 * <p>
 * The generated entity of a {@code @TenantScoped} type stored through R2DBC carries it on its {@code tenantId}
 * property, next to {@code @InsertOnlyProperty}: the tenant is written once, when the row is created, and never by
 * a later write. {@link R2dbcTenancy} finds the property through this marker, so every statement it confines names
 * the same column the generated migration creates.
 * </p>
 *
 * {@snippet :
 *
 * @R2dbcTenantColumn
 * @InsertOnlyProperty
 * @Column("tenant_id")
 * private String tenantId;
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcTenancy
 * @since  0.9.0
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface R2dbcTenantColumn {}

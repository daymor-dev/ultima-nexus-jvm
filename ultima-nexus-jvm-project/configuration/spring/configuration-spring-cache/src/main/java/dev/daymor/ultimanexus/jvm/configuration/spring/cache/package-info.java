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

/**
 * Vendor-neutral cache auto-configuration.
 *
 * <p>
 * Registers the framework's
 * {@link dev.daymor.ultimanexus.jvm.application.contract.cache.CacheKeyGenerator}
 * (the {@code Object::toString} default) and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.CacheRegionResolver}
 * beans when no user-supplied bean exists, and exposes the
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.cache.CacheProperties}
 * record bound to the {@code ultima-nexus.cache.*} namespace.
 * </p>
 *
 * <p>
 * The actual {@code CacheManager} is auto-configured by Spring
 * Boot's own cache auto-configure (which picks Caffeine / Redis /
 * Hazelcast / Infinispan / JCache / Simple based on classpath
 * detection or {@code spring.cache.type}). This module deliberately
 * does NOT register a {@code CacheManager} bean — Spring Boot
 * already does that correctly.
 * </p>
 *
 * <p>
 * Backs off completely when {@code ultima-nexus.cache.enabled} is
 * set to {@code false} (master kill-switch).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.cache;

import org.jspecify.annotations.NullMarked;

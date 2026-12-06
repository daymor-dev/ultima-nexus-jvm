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
 * Framework-shipped MapStruct configuration shared by every
 * framework-generated mapper interface.
 *
 * <p>
 * This package contains exactly one type:
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.mapstruct.config.UltimaNexusMapperConfig}
 * — a {@code @MapperConfig} interface every generated mapper
 * references via {@code @Mapper(config =
 * UltimaNexusMapperConfig.class)}. Centralising the configuration
 * keeps generated interfaces minimal and makes the framework's
 * defaults visible in one place.
 * </p>
 *
 * <p>
 * The configuration is deliberately framework-neutral:
 * </p>
 * <ul>
 * <li>{@code componentModel = "default"} — the generated
 * {@code *Impl} class carries no DI-framework annotations and ships
 * with a public no-arg constructor plus a static {@code INSTANCE}
 * accessor via {@code Mappers.getMapper(...)}. Spring consumers flip
 * to the {@code spring} component model at compile time by setting
 * the annotation-processor option
 * {@code -Amapstruct.defaultComponentModel=spring} (the framework's
 * {@code dev.daymor.ultimanexus.jvm.gradle.feature.mapstruct-spring}
 * convention plugin handles this).</li>
 * <li>{@code injectionStrategy = CONSTRUCTOR} — when a DI framework
 * is wired in, dependencies are constructor-injected, never
 * field-injected.</li>
 * <li>{@code nullValuePropertyMappingStrategy = IGNORE} — null
 * sources do not overwrite non-null targets during partial updates
 * (the right default for PATCH-style operations).</li>
 * <li>{@code nullValueCheckStrategy = ALWAYS} — every source
 * property is null-checked before being read (jspecify
 * {@code @Nullable} is not consulted by MapStruct 1.6.x).</li>
 * <li>{@code unmappedTargetPolicy = ERROR} — refuses to compile if a
 * target component is unbound, catching drift between domain and
 * generated DTO at build time.</li>
 * <li>{@code unmappedSourcePolicy = WARN} — domain fields the DTO
 * intentionally excludes (auto-defaults: id excluded from
 * REQUEST, etc.) emit a warning but do not fail.</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.mapstruct.config;

import org.jspecify.annotations.NullMarked;

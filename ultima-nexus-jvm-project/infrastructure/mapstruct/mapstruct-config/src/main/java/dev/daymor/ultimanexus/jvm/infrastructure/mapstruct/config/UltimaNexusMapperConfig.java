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

package dev.daymor.ultimanexus.jvm.infrastructure.mapstruct.config;

import org.mapstruct.InjectionStrategy;
import org.mapstruct.MapperConfig;
import org.mapstruct.NullValueCheckStrategy;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

/**
 * Centralised {@code @MapperConfig} referenced by every
 * framework-generated mapper interface.
 *
 * <p>
 * Generated mappers use {@code @Mapper(config =
 * UltimaNexusMapperConfig.class)} so the framework's defaults
 * (component model, injection strategy, null handling, unmapped
 * policies) appear in exactly one place and stay consistent across
 * every entity's Domain&#x2194;Dto and Domain&#x2194;Entity mapper.
 * </p>
 *
 * <p>
 * The configuration is intentionally framework-neutral. The
 * generated {@code *Impl} class produced by MapStruct's annotation
 * processor carries no DI-framework annotations and exposes a public
 * no-arg constructor plus a static {@code INSTANCE} accessor via
 * {@code Mappers.getMapper(...)} — it can be instantiated by a
 * Spring component scanner, a CDI container, a manual factory, or a
 * test that wants a pre-wired instance. Consumers running under
 * Spring switch the entire build to the {@code spring} component
 * model by setting the annotation-processor option
 * {@code -Amapstruct.defaultComponentModel=spring} (handled
 * automatically by the
 * {@code dev.daymor.ultimanexus.jvm.gradle.feature.mapstruct-spring}
 * convention plugin).
 * </p>
 *
 * <p>
 * Per-attribute rationale:
 * </p>
 * <ul>
 * <li>{@code componentModel} is intentionally left unset. When
 * neither the {@code @Mapper} nor the referenced
 * {@code @MapperConfig} specifies a component model, MapStruct's
 * annotation processor consults the
 * {@code -Amapstruct.defaultComponentModel} compiler argument and
 * falls back to {@code default} otherwise. Spring consumers wire
 * the Spring component model in via the Gradle convention plugin
 * named above; non-Spring consumers get the {@code default} model
 * (no DI-framework annotations on the generated {@code *Impl}).</li>
 * <li>{@code injectionStrategy = CONSTRUCTOR} ensures that when a DI
 * framework is used, nested-mapper dependencies are constructor
 * arguments (not field-injected). Aligns with the framework's
 * broader rule against field injection.</li>
 * <li>{@code nullValuePropertyMappingStrategy = IGNORE} means a
 * {@code null} value on a source property does not overwrite a
 * non-null value on the target. This is the correct default for
 * PATCH-style partial updates (a {@code null} field on the request
 * body means &quot;leave the existing value alone&quot;, not
 * &quot;clear it&quot;).</li>
 * <li>{@code nullValueCheckStrategy = ALWAYS} ensures every source
 * property read is null-guarded before invocation, even when the
 * type system would not normally require it. MapStruct 1.6.x does
 * not consult {@code jspecify} {@code @Nullable} / {@code @NullMarked}
 * annotations when deciding null-checks, so {@code ALWAYS} is the
 * safe explicit default.</li>
 * <li>{@code unmappedTargetPolicy = ERROR} fails the build if the
 * generated DTO has a property the mapper does not bind — catching
 * drift between the user's domain type and the auto-generated DTO
 * at compile time rather than at first request.</li>
 * <li>{@code unmappedSourcePolicy = IGNORE} permits the source/target
 * asymmetry that is intentional throughout the framework: a domain
 * field the DTO excludes by membership rule (e.g. the id absent from
 * a request DTO), and — in the reverse Entity → Domain direction —
 * the entity's server-controlled columns ({@code version}, audit
 * timestamps) that the domain deliberately never carries. These are
 * by-design omissions, not drift, so they must not warn (a warning
 * would fail any consumer compiling with {@code -Werror}). Drift in
 * the other direction is still caught by
 * {@code unmappedTargetPolicy = ERROR}.</li>
 * </ul>
 *
 * {@snippet :
 * import org.mapstruct.Mapper;
 * import org.mapstruct.MappingTarget;
 *
 * @Mapper(config = UltimaNexusMapperConfig.class)
 * public interface CompanyDtoMapper {
 *
 *     CompanyDto toDto(Company domain);
 *
 *     Company toDomain(CompanyDto dto);
 *
 *     void updateDomainFromDto(CompanyDto dto, @MappingTarget Company.CompanyBuilder builder);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@MapperConfig(
    injectionStrategy = InjectionStrategy.CONSTRUCTOR,
    nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
    nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS,
    unmappedTargetPolicy = ReportingPolicy.ERROR,
    unmappedSourcePolicy = ReportingPolicy.IGNORE)
public interface UltimaNexusMapperConfig {

    // Marker configuration interface — every generated @Mapper references this via `config = ...`.
}

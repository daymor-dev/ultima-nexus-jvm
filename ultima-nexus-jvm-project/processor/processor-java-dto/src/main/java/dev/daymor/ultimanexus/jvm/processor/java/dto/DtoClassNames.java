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

package dev.daymor.ultimanexus.jvm.processor.java.dto;

import com.squareup.javapoet.ClassName;

/**
 * Centralised {@link ClassName} constants for MapStruct and
 * framework infrastructure types referenced from generated DTO
 * mapper interfaces.
 *
 * <p>
 * Generators reference these constants instead of inline
 * {@link com.squareup.javapoet.ClassName#get(String, String, String...)} calls so the
 * {@code (package, simple-name)} pairs live in one auditable
 * place — the framework rule for keeping JavaPoet class-name
 * literals out of generator bodies.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.DataClass")
public final class DtoClassNames {

    /** MapStruct {@code @Mapper} annotation. */
    public static final ClassName MAPPER = mapstruct("Mapper");

    /** MapStruct {@code @Mapping} annotation. */
    public static final ClassName MAPPING = mapstruct("Mapping");

    /** MapStruct's {@code @Named} qualifier. */
    public static final ClassName NAMED = mapstruct("Named");

    /** MapStruct {@code @MappingTarget} annotation. */
    public static final ClassName MAPPING_TARGET = mapstruct("MappingTarget");

    /** MapStruct's {@code @AfterMapping}. */
    public static final ClassName AFTER_MAPPING = mapstruct("AfterMapping");

    /** MapStruct {@code @BeanMapping} annotation. */
    public static final ClassName BEAN_MAPPING = mapstruct("BeanMapping");

    /** MapStruct {@code @Builder} annotation (nested in {@code @BeanMapping}). */
    public static final ClassName MAPSTRUCT_BUILDER = mapstruct("Builder");

    /** Framework-shipped {@code UltimaNexusMapperConfig}. */
    public static final ClassName ULTIMA_NEXUS_MAPPER_CONFIG
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.mapstruct.config", "UltimaNexusMapperConfig");

    /** Framework-shipped {@code Identifiable} marker interface. */
    public static final ClassName IDENTIFIABLE
        = ClassName.get("dev.daymor.ultimanexus.jvm.domain.identifiable", "Identifiable");

    /** DSL-JSON's {@code CompiledJson}, driving compile-time converter generation. */
    public static final ClassName COMPILED_JSON = dslJson("CompiledJson");

    /** DSL-JSON's {@code JsonAttribute}, excluding a member from the converter. */
    public static final ClassName JSON_ATTRIBUTE = dslJson("JsonAttribute");

    private DtoClassNames() {

        // Not instantiable
    }

    private static ClassName mapstruct(final String simpleName) {

        return ClassName.get("org.mapstruct", simpleName);
    }

    /**
     * Builds a {@link ClassName} in the DSL-JSON annotation package.
     *
     * @param  simpleName the annotation's simple name.
     * @return            the qualified class name.
     */
    private static ClassName dslJson(final String simpleName) {

        return ClassName.get("com.dslplatform.json", simpleName);
    }
}

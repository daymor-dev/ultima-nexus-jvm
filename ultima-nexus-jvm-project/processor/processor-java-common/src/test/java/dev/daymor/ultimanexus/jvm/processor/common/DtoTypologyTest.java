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

package dev.daymor.ultimanexus.jvm.processor.common;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DtoTypology} per-mode accessor behaviour
 * across {@link DtoTypology#SAME}, {@link DtoTypology#single},
 * and {@link DtoTypology#split} factories.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DtoTypologyTest {

    /** Fixture DTO sub-package shared by all DTO class names. */
    private static final String DTO_PACKAGE = "com.example.dto";

    /** Fixture entity type used as the fallback in {@code *Or} accessors. */
    private static final ClassName ENTITY = ClassName.get("com.example.persistence", "CompanyEntity");

    /** Fixture domain type. */
    private static final ClassName DOMAIN = ClassName.get("com.example", "Company");

    /** Fixture unified DTO type (SINGLE mode). */
    private static final ClassName SINGLE_DTO = ClassName.get(DTO_PACKAGE, "CompanyDto");

    /** Fixture request DTO type (SPLIT mode). */
    private static final ClassName REQUEST = ClassName.get(DTO_PACKAGE, "CompanyRequest");

    /** Fixture response DTO type (SPLIT mode). */
    private static final ClassName RESPONSE = ClassName.get(DTO_PACKAGE, "CompanyResponse");

    /** Fixture patch-request DTO type (SPLIT mode with {@code @Patch}). */
    private static final ClassName PATCH_REQUEST = ClassName.get(DTO_PACKAGE, "CompanyPatchRequest");

    /** Fixture Domain↔Dto mapper type. */
    private static final ClassName DTO_MAPPER = ClassName.get(DTO_PACKAGE, "CompanyDtoMapper");

    /** Fixture Domain↔Entity mapper type. */
    private static final ClassName ENTITY_MAPPER = ClassName.get(DTO_PACKAGE, "CompanyEntityMapper");

    @Test
    void shouldFallBackToEntityWhenSameTypology() {

        final DtoTypology typology = DtoTypology.SAME;

        assertThat(typology.isSame()).isTrue();
        assertThat(typology.types()).isNull();
        assertThat(typology.dtoTypeOr(ENTITY)).isEqualTo(ENTITY);
        assertThat(typology.requestTypeOr(ENTITY)).isEqualTo(ENTITY);
        assertThat(typology.responseTypeOr(ENTITY)).isEqualTo(ENTITY);
        assertThat(typology.patchRequestType()).isNull();
        assertThat(typology.domainTypeOr(ENTITY)).isEqualTo(ENTITY);
    }

    @Test
    void shouldExposeUnifiedDtoForBothRequestAndResponseWhenSingleMode() {

        final DtoTypology typology = DtoTypology.single(SINGLE_DTO, DOMAIN, DTO_MAPPER, ENTITY_MAPPER);

        assertThat(typology.isSame()).isFalse();
        assertThat(typology.dtoTypeOr(ENTITY)).isEqualTo(SINGLE_DTO);
        assertThat(typology.requestTypeOr(ENTITY)).isEqualTo(SINGLE_DTO);
        assertThat(typology.responseTypeOr(ENTITY)).isEqualTo(SINGLE_DTO);
        assertThat(typology.patchRequestType()).isNull();
        assertThat(typology.domainTypeOr(ENTITY)).isEqualTo(DOMAIN);
        assertThat(typology.dtoMapperType()).isEqualTo(DTO_MAPPER);
        assertThat(typology.entityMapperType()).isEqualTo(ENTITY_MAPPER);
    }

    @Test
    void shouldExposeDistinctRequestAndResponseWhenSplitModeWithPatch() {

        final DtoTypology typology
            = DtoTypology.split(REQUEST, RESPONSE, PATCH_REQUEST, DOMAIN, DTO_MAPPER, ENTITY_MAPPER);

        assertThat(typology.isSame()).isFalse();
        assertThat(typology.requestTypeOr(ENTITY)).isEqualTo(REQUEST);
        assertThat(typology.responseTypeOr(ENTITY)).isEqualTo(RESPONSE);
        assertThat(typology.patchRequestType()).isEqualTo(PATCH_REQUEST);
        assertThat(typology.dtoTypeOr(ENTITY)).isEqualTo(RESPONSE);
        assertThat(typology.domainTypeOr(ENTITY)).isEqualTo(DOMAIN);
    }

    @Test
    void shouldOmitPatchRequestWhenSplitModeWithoutPatch() {

        final DtoTypology typology = DtoTypology.split(REQUEST, RESPONSE, null, DOMAIN, DTO_MAPPER, ENTITY_MAPPER);

        assertThat(typology.requestTypeOr(ENTITY)).isEqualTo(REQUEST);
        assertThat(typology.responseTypeOr(ENTITY)).isEqualTo(RESPONSE);
        assertThat(typology.patchRequestType()).isNull();
    }

    @Test
    void shouldExposeSingleDtoSlotOnlyWhenSingleDtoTypesFactory() {

        final DtoTypology.DtoTypes types = DtoTypology.DtoTypes.singleDto(SINGLE_DTO);

        assertThat(types.dto()).isEqualTo(SINGLE_DTO);
        assertThat(types.request()).isNull();
        assertThat(types.response()).isNull();
        assertThat(types.patchRequest()).isNull();
    }

    @Test
    void shouldExposeSplitSlotsOnlyWhenSplitDtosTypesFactory() {

        final DtoTypology.DtoTypes types = DtoTypology.DtoTypes.splitDtos(REQUEST, RESPONSE, PATCH_REQUEST);

        assertThat(types.dto()).isNull();
        assertThat(types.request()).isEqualTo(REQUEST);
        assertThat(types.response()).isEqualTo(RESPONSE);
        assertThat(types.patchRequest()).isEqualTo(PATCH_REQUEST);
    }
}

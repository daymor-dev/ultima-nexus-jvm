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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.dto.ParcelDto;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test for the user-supplied {@link ParcelDtoMapperOverride},
 * the escape-hatch DTO mapper whose Domain→DTO direction uppercases
 * the label. The generated suites cannot cover this bean because the
 * uppercasing is the entire point of the customization, so its branch
 * behaviour is verified here directly with no Spring context.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ParcelDtoMapperOverrideTest {

    /** Lower-case label asserted to survive the DTO→Domain direction unchanged. */
    private static final String LOWER_LABEL = "lower-label";

    /** The user-supplied mapper under test. */
    private final ParcelDtoMapperOverride mapper = new ParcelDtoMapperOverride();

    @Test
    void shouldUppercaseLabelWhenMappingDomainToDto() {

        final UUID id = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
        final ParcelModel source = ParcelModel.builder().id(id).label("product-alpha").build();

        final ParcelDto result = mapper.toDto(source);

        assertThat(result.id()).isEqualTo(id);
        assertThat(result.label()).isEqualTo("PRODUCT-ALPHA");
    }

    @Test
    void shouldReturnNullDtoWhenDomainSourceIsNull() {

        final ParcelDto result = mapper.toDto(null);

        assertThat(result).isNull();
    }

    @Test
    void shouldPreserveNullLabelWhenMappingDomainToDto() {

        final ParcelModel source = ParcelModel.builder().id(UUID.randomUUID()).label(null).build();

        final ParcelDto result = mapper.toDto(source);

        assertThat(result.label()).isNull();
    }

    @Test
    void shouldMapDtoToDomainWithoutModification() {

        final UUID id = UUID.randomUUID();
        final ParcelDto source = new ParcelDto(id, LOWER_LABEL);

        final ParcelModel result = mapper.toDomain(source);

        assertThat(result.getId()).isEqualTo(id);
        assertThat(result.getLabel()).isEqualTo(LOWER_LABEL);
    }

    @Test
    void shouldReturnNullDomainWhenDtoSourceIsNull() {

        final ParcelModel result = mapper.toDomain(null);

        assertThat(result).isNull();
    }

    @Test
    void shouldRoundTripDtoThroughDomainPreservingUppercaseOnReDto() {

        final UUID id = UUID.randomUUID();
        final ParcelDto original = new ParcelDto(id, "round-trip");

        final ParcelDto result = mapper.toDto(mapper.toDomain(original));

        assertThat(result.id()).isEqualTo(id);
        assertThat(result.label()).isEqualTo("ROUND-TRIP");
    }
}

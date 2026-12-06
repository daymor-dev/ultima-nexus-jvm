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

import java.util.Locale;

import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.dto.ParcelDto;

/**
 * User-supplied Domain↔DTO mapper bridging {@link ParcelModel} and
 * the framework-generated {@code ParcelDto}, declared as the
 * {@code dtoMapper} attribute on {@link Parcel}'s
 * {@code @GenerateDto}.
 *
 * <p>
 * The escape hatch accepts any class declared as a Spring bean — the
 * framework only requires the {@code toDto} / {@code toDomain}
 * method shape. This implementation forgoes MapStruct to keep the
 * example minimal and uses a {@code @Component} bean declaration
 * directly.
 * </p>
 *
 * <p>
 * The Domain→DTO direction deliberately uppercases the label so the
 * functional test can prove the user-supplied bean — not a generated
 * one — is the bean the controller invokes.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
public class ParcelDtoMapperOverride {

    /**
     * Domain→DTO direction. Uppercases the label as a sentinel for
     * the functional test.
     *
     * @param  source the domain model
     * @return        the wire DTO
     */
    public ParcelDto toDto(final ParcelModel source) {

        if (source == null) {

            return null;
        }
        final String label;

        if (source.getLabel() == null) {

            label = null;
        } else {

            label = source.getLabel().toUpperCase(Locale.ROOT);
        }
        return new ParcelDto(source.getId(), label);
    }

    /**
     * DTO→Domain direction. Constructs a {@link ParcelModel} from
     * the inbound DTO without modification.
     *
     * @param  source the wire DTO
     * @return        the domain model
     */
    public ParcelModel toDomain(final ParcelDto source) {

        if (source == null) {

            return null;
        }
        return ParcelModel.builder().id(source.id()).label(source.label()).build();
    }
}

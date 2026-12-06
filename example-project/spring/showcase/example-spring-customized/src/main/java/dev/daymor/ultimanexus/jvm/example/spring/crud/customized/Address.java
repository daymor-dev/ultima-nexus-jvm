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

import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

/**
 * An embeddable value object representing a postal address.
 *
 * <p>
 * Demonstrates the framework's automatic {@code @Embeddable}
 * detection. The annotation processor generates
 * {@code @Embedded} on the entity field instead of
 * {@code @Column}.
 * </p>
 *
 * {@snippet :
 *
 * Address address = new Address("123 Main St", "Springfield", "62704");
 * }
 *
 * @param  street  the street address
 * @param  city    the city name
 * @param  zipCode the postal code
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@Embeddable
public record Address(@Nullable String street, @Nullable String city, @Nullable String zipCode)
    implements java.io.Serializable {}

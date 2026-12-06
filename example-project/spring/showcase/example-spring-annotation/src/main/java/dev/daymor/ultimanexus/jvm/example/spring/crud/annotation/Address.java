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

package dev.daymor.ultimanexus.jvm.example.spring.crud.annotation;

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Postal address value object (auto-detected as embeddable).
 *
 * <p>
 * The {@code phoneNumbers} component exercises nested
 * {@code @ElementCollection} support: the framework auto-detects
 * the {@code List<String>} component and emits the JPA collection
 * annotations on the generated embeddable's field, with the
 * collection table joining back to the owner entity's identity
 * column per the JPA-spec join behaviour for collections nested
 * inside an embeddable.
 * </p>
 *
 * {@snippet :
 *
 * Address address = new Address("123 Main St", "Springfield", "62704", List.of("+1-555-0100", "+1-555-0101"));
 * }
 *
 * @param  street       the street address
 * @param  city         the city name
 * @param  zipCode      the postal code
 * @param  phoneNumbers the ordered phone numbers reachable at this
 *                      address (auto-element-collection nested inside
 *                      the embeddable)
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
public record Address(
    @Nullable String street, @Nullable String city, @Nullable String zipCode, @Nullable List<String> phoneNumbers) {}

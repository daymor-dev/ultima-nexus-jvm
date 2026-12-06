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
 * User-supplied wire DTOs for the customized example. The framework
 * normally emits the request / response / patch records into this
 * sub-package when {@code @GenerateDto} is applied; the records in
 * this package opt into the per-DTO-slot escape hatches (e.g.
 * {@code @GenerateDto(request = ..., response = ...)} on
 * {@code Discount}) and are wired into the generated controller and
 * mapper in place of the otherwise auto-generated records.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.crud.customized.dto;

import org.jspecify.annotations.NullMarked;

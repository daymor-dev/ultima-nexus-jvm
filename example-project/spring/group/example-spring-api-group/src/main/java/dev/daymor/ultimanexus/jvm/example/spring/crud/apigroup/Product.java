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

package dev.daymor.ultimanexus.jvm.example.spring.crud.apigroup;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CrudApi;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.ReadOnlyApi;

/**
 * Product entity declaring its whole stack with one composed annotation.
 *
 * <p>
 * {@link CrudApi} stands in for the generation trigger plus the query surface it
 * bundles, so this record declares no stack or query configuration of its own
 * and still generates the full CRUD API with filtering and counting. The
 * bundle's own {@code path} maps that API under {@code /catalogue} instead of
 * the {@code /products} derived from the record's name.
 * </p>
 *
 * <p>
 * The {@code region} field points at a record whose trigger is carried by
 * {@link ReadOnlyApi} rather than written directly, so it also proves that a
 * bundling annotation makes a type a relationship target exactly as the trigger
 * it bundles would.
 * </p>
 *
 * {@snippet :
 *
 * Product product = new Product(null, "Keyboard", region); // served under /api/catalogue
 * }
 *
 * @param  id     The unique identifier.
 * @param  name   The product name.
 * @param  region The region the product is sold in.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@CrudApi(path = "/catalogue")
@GenerateTests
public record Product(@Nullable UUID id, @NotBlank String name, @Nullable Region region) {}

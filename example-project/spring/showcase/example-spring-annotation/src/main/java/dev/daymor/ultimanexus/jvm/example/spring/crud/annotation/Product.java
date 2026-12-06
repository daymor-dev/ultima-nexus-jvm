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

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BusinessKey;
import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;

/**
 * Product catalogue entry keyed by its SKU — entity-only
 * showcase of {@link BusinessKey}.
 *
 * <p>
 * Demonstrates the full business-key emission path: Hibernate's
 * {@code @NaturalId} on {@code sku}, an auto-derived
 * {@code @Column(unique = true)}, and a class-level
 * {@code @NaturalIdCache} because the catalog changes rarely
 * and benefits from 2L caching.
 * </p>
 *
 * <p>
 * Placed on its own top-level record (rather than as a nested
 * type inside {@link Tier1Showcase}) to keep the generated PMD
 * filter merging working across the entity-shape sibling
 * annotations. {@link GenerateEntity} is the integration point
 * for {@code @BusinessKey}, {@code @Id(strategy)},
 * {@code @Schema}, {@code @Check}, {@code @Indexed} and
 * {@code @Unique}; threading these knobs through the full CRUD
 * stack is tracked separately.
 * </p>
 *
 * {@snippet :
 *
 * Product p = new Product(null, "SKU-42", "Widget");
 * // Generated ProductEntity carries:
 * // class-level @NaturalIdCache
 * // field @NaturalId @Column(unique = true) String sku
 * }
 *
 * @param  id   the generated identifier
 * @param  sku  the stock-keeping unit (business key)
 * @param  name the product name
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateEntity
public record Product(@Nullable UUID id, @BusinessKey(cached = true) String sku, String name) {}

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

package dev.daymor.ultimanexus.jvm.example.spring.crud.query;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Filter;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Catalog entity showcasing dynamic querying in isolation.
 *
 * <p>
 * {@link Queryable} makes the generator weave the {@code CatalogController}
 * with a filterable / countable / aggregatable read surface:
 * {@code GET /catalogs?name=...&op=LIKE}, {@code GET /catalogs/count},
 * and the grouped-aggregate endpoint — with nothing else in the app to
 * distract from the query feature.
 * </p>
 *
 * {@snippet :
 *
 * Catalog catalog = new Catalog(null, "Spring catalog");
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The catalog name (filterable, countable, aggregatable).
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Queryable(filterable = true, count = true, aggregate = true)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Catalog(@Nullable UUID id, @Filter(operators = {
    Operator.EQ, Operator.LIKE, Operator.STARTS_WITH
    }) String name){
}

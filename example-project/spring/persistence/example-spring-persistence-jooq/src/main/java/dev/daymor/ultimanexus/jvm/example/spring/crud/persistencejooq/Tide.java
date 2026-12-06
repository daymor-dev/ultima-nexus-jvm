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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejooq;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Aggregatable;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Groupable;
import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;

/**
 * Tide reading entity, published read-only over REST and persisted by the jOOQ backend.
 *
 * <p>
 * The API serves the readings and creates none: they are recorded by the application itself. The generated
 * functional suite therefore writes the rows it reads straight into the {@code tide} table through the
 * {@code DSLContext}, and names no JPA type.
 * </p>
 *
 * {@snippet :
 *
 * Tide tide = new Tide(null, "harbour", 42);
 * }
 *
 * @param  id      The unique identifier.
 * @param  station The station the reading was taken at.
 * @param  level   The water level, in centimetres.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(operations = {
    CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.AGGREGATE
})
@PersistJooq
@Queryable(filterable = true, aggregate = true)
@GenerateMigration
@GenerateTests
public record Tide(@Nullable UUID id, @Groupable String station, @Aggregatable int level) {

}

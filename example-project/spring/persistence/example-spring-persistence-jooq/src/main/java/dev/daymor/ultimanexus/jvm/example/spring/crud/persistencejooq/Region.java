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

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;
import dev.daymor.ultimanexus.jvm.annotation.StoreFile;

/**
 * Region entity a {@link Waypoint} belongs to, showing a to-one
 * relationship persisted by the jOOQ backend.
 *
 * <p>
 * jOOQ has no association mapping of its own, so the generated adapter
 * writes this relationship as the {@code region_id} foreign-key column on
 * the waypoint's own table and reads it back by selecting the region
 * through that key. Nothing is lazy — the fetch is an explicit query, the
 * way jOOQ intends.
 * </p>
 *
 * <p>
 * A region also holds one chart: {@code @StoreFile(single = true)} makes every upload replace the
 * chart before it. The database decides which upload is current, in one statement the jOOQ backend
 * generates, so uploads that overlap leave exactly one chart.
 * </p>
 *
 * {@snippet :
 *
 * Region region = new Region(null, "north-sea");
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The region name.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJooq
@GenerateMigration
@StoreFile(name = "chart", single = true)
@GenerateTests
public record Region(@Nullable UUID id, String name) {

}

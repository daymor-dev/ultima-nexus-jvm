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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejdbc;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Aggregatable;
import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Groupable;
import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Searchable;

/**
 * Berth entity showcasing the Spring Data JDBC persistence backend in
 * isolation.
 *
 * <p>
 * {@link PersistJdbc} makes the generator emit this entity's full CRUD
 * output adapter over Spring Data's {@code JdbcAggregateTemplate} instead
 * of a JPA repository — proving the persistence port is ORM-agnostic. The
 * generated entity carries Spring Data's relational {@code @Table} /
 * {@code @Id} / {@code @Column} mapping rather than JPA's, and
 * {@link GenerateMigration} supplies the table it maps to. Unlike JPA
 * there is no persistence context, no lazy loading, and no dirty
 * checking: every read is a query and every write is an explicit
 * statement.
 * </p>
 *
 * {@snippet :
 *
 * Berth berth = new Berth(null, "north-quay-3", 12);
 * }
 *
 * @param  id       The unique identifier.
 * @param  name     The berth name, searchable and groupable.
 * @param  capacity The number of vessels the berth holds, groupable and
 *                  summable.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJdbc
@Queryable(filterable = true)
@GenerateMigration
@ExposeRest
@GenerateTests(performance = true)
public record Berth(@Nullable UUID id, @Searchable @Groupable String name, @Aggregatable int capacity) {

}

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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeGraphQl;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * A reactively persisted ledger served over GraphQL, with its roles enforced
 * per operation.
 *
 * <p>
 * The reactive proof of {@link ExposeGraphQl}: the generated resolver answers
 * every query and mutation with a publisher read from the reactive service, and
 * that is what lets {@link Secured} hold over GraphQL on this stack — a reactive
 * application evaluates a role guard when the returned publisher is subscribed.
 * A caller holding {@code USER} may read ledgers and one holding {@code ADMIN}
 * may write them; anyone else is refused on the one GraphQL endpoint as they
 * would be on the REST routes.
 * </p>
 *
 * {@snippet :
 *
 * Ledger ledger = new Ledger(null, "Operating", 12);
 * }
 *
 * @param  id      The unique identifier.
 * @param  name    The ledger's name.
 * @param  entries How many entries the ledger holds.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistR2dbc
@ExposeGraphQl
@Queryable(filterable = true)
@Secured(readRoles = "USER", writeRoles = "ADMIN")
@GenerateTests
public record Ledger(@Nullable UUID id, String name, int entries) {}

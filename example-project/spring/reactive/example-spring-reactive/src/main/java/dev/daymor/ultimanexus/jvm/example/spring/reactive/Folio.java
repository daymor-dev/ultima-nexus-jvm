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

import dev.daymor.ultimanexus.jvm.annotation.CacheTier;
import dev.daymor.ultimanexus.jvm.annotation.Cached;
import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;

/**
 * A reactively persisted, optimistic-locking and audited folio whose functional tests are generated.
 *
 * <p>
 * It proves that the generated conditional-request suite of a versioned reactive entity changes the stored row
 * through the R2DBC template the application writes with, so a stale {@code If-Match} is answered with
 * {@code 412 Precondition Failed}. Being auditable, it also records when and by whom each row was created and last
 * modified, answers that instant as {@code Last-Modified}, and has the generated {@code Last-Modified} suite run
 * against it; {@code FolioAuditFT} proves the stamping with a signed-in author.
 * </p>
 *
 * {@snippet :
 *
 * Folio folio = new Folio(null, "Annual report");
 * }
 *
 * @param  id    The unique identifier.
 * @param  title The folio title.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
// The reactive stack has no service-tier cache, so the HTTP Cache-Control header is the whole of @Cached here;
// the service tier is switched off and the entity (unsecured, unowned) answers a public five minute policy.
@Cached(service = CacheTier.OFF, ttl = "5m")
@GenerateStack(entity = @EntityConfig(versioned = true, auditable = true))
@ExposeReactiveRest
@PersistR2dbc
@Queryable(filterable = true)
@GenerateTests
public record Folio(@Nullable UUID id, String title) {}

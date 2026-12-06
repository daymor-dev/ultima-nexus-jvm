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

import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;

/**
 * A reactively persisted docket that two clients can edit without overwriting each other.
 *
 * <p>
 * {@code versioned = true} gives the R2DBC entity Spring Data's optimistic-locking {@code version} column, which the
 * migration adds with a default of {@code 0}. A read answers the version as the {@code ETag} header and as the
 * {@code version} property of the body; a write that names a version in {@code If-Match} changes the row only while the
 * row still holds it, and answers {@code 412 Precondition Failed} when another client wrote first.
 * </p>
 *
 * {@snippet :
 *
 * Docket docket = new Docket(null, "Quarterly filing");
 * }
 *
 * @param  id    The unique identifier.
 * @param  title The docket title.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack(entity = @EntityConfig(versioned = true))
@ExposeReactiveRest
@PersistR2dbc
public record Docket(@Nullable UUID id, String title) {}

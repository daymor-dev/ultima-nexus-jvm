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

import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.Filter;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;

/**
 * Gangway entity: a to-one reference to a {@link Wharf} on the Spring Data R2DBC persistence backend, filtered through
 * the related row.
 *
 * <p>
 * {@code @Filter(traversable = true)} lets a request filter Gangways by the Wharf's own name
 * ({@code ?wharfNameEq=...}); the store holds the reference as a key, so the generated adapter resolves the
 * related rows through Wharf's own output port, which keeps the tenant, ownership and soft-delete confinement
 * of the related rows in force.
 * </p>
 *
 * {@snippet :
 *
 * Gangway gangway = new Gangway(null, "berth-1", wharf);
 * }
 *
 * @param  id    The unique identifier.
 * @param  label The Gangway's label.
 * @param  wharf The Wharf the Gangway belongs to, stored as a key.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack
@PersistR2dbc
@Queryable(filterable = true)
@ExposeReactiveRest
@GenerateTests
public record Gangway(
    @Nullable UUID id, String label, @Filter(traversable = true)
    @Relationship(type = RelationshipType.MANY_TO_ONE, generate = RelationshipFeature.FIND) @Nullable Wharf wharf) {

}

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

import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveMessaging;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Persistence;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;

/**
 * A reactively persisted dossier whose deletion can be undone.
 *
 * <p>
 * {@code softDelete = true} makes a {@code DELETE} hide the row instead of removing it: the generated R2DBC entity maps
 * an insert-only {@code deleted} flag column, the migration creates it, and the adapter flags the row in one statement
 * that matches only a visible row. Every read -- by id, the page, the count -- sees the visible rows alone, and a
 * second delete of a hidden dossier answers {@code 404} like an unknown id. {@code restorable = true} adds
 * {@code POST /api/dossiers/{id}/restore}, which answers {@code 204} and shows the row again (and {@code 404} for a
 * dossier that is not deleted), and {@code GET /api/dossiers/deleted}, which streams the trash. The same operations
 * arrive as broker messages too: the {@code dossierDelete} function hides a row and the {@code dossierRestore} function
 * shows it again.
 * </p>
 *
 * <p>
 * The bulk delete ({@code DELETE /bulk}) goes through the same single-row delete, so it soft-deletes too: the rows
 * stay, hidden and restorable.
 * </p>
 *
 * {@snippet :
 *
 * Dossier dossier = new Dossier(null, "Annual audit");
 * }
 *
 * @param  id    The unique identifier.
 * @param  title The dossier title.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack(entity = @EntityConfig(softDelete = true))
@Persistence(restorable = true)
@ExposeReactiveRest
@ExposeReactiveMessaging
@PersistR2dbc
@Bulk(operations = BulkOperation.DELETE_ALL_BY_ID)
@Queryable(filterable = true)
@GenerateTests
public record Dossier(@Nullable UUID id, String title) {}

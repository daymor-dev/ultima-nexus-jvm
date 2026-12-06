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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Dedupe;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.StoreFile;

/**
 * Brochure entity showing the same file erasure as {@link Manual} on the jOOQ store.
 *
 * <p>
 * Erasing an owner removes the owner's brochures, the file rows attached to them and the stored objects no other
 * file uses, whichever store keeps the rows. Its files are scoped to the caller exactly like the manual's.
 * </p>
 *
 * {@snippet :
 *
 * Brochure brochure = new Brochure(null, "Spring sale", "alice");
 * }
 *
 * @param  id    The unique identifier.
 * @param  title The brochure's title (non-nullable).
 * @param  owner The subject the brochure belongs to.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack
@GenerateDto(mode = GenerateDtoMode.NONE)
@PersistJooq
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy(value = "owner", sharedRoles = "ADMIN")
@StoreFile(dedupe = Dedupe.CHECKSUM)
public record Brochure(@Nullable UUID id, String title, @Nullable String owner) {

}

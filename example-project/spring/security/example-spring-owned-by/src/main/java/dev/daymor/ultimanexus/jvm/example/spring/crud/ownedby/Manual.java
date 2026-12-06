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
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.StoreFile;

/**
 * Manual entity showing that erasing an owner also removes the files attached to the owner's rows.
 *
 * <p>
 * {@link StoreFile} gives each manual its own files and {@link OwnedBy} makes the manual its owner's. When the
 * owner is erased the one {@code OwnedDataErasure} call removes the manuals and, with them, the file rows and the
 * stored objects: an object is deleted once the erasing transaction has committed, so a rollback loses none,
 * and because the files deduplicate by content an object another owner's file still uses is kept.
 * </p>
 *
 * <p>
 * The files are exactly as visible as the manual: another subject gets {@code 404} on every file route of a manual
 * that is not theirs, as for one that does not exist. A manual nobody owns is shared: every subject reads its files,
 * and only an {@code ADMIN} may add or remove one ({@code OwnedFileAccessFT}).
 * </p>
 *
 * {@snippet :
 *
 * Manual manual = new Manual(null, "Dishwasher", "alice");
 * }
 *
 * @param  id    The unique identifier.
 * @param  title The manual's title (non-nullable).
 * @param  owner The subject the manual belongs to.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy(value = "owner", sharedRoles = "ADMIN")
@StoreFile(dedupe = Dedupe.CHECKSUM)
public record Manual(@Nullable UUID id, String title, @Nullable String owner) {

}

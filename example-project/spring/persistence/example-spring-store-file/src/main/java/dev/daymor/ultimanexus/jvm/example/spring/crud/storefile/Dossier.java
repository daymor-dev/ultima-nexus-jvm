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

package dev.daymor.ultimanexus.jvm.example.spring.crud.storefile;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.StoreFile;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Dossier entity showcasing file attachments in isolation.
 *
 * <p>
 * Alongside the full CRUD stack {@link GenerateStack} emits, {@link StoreFile}
 * generates a {@code DossierFileSubResourceController} exposing four
 * attachment endpoints under the dossier resource — {@code POST
 * /dossiers/{id}/files} to upload a multipart file, {@code GET
 * /dossiers/{id}/files} to list what is attached, {@code GET
 * /dossiers/{id}/files/{fileId}} to stream one back, and {@code DELETE
 * /dossiers/{id}/files/{fileId}} to remove it — persisting only the metadata
 * row while the bytes cross the vendor-neutral {@code FileStoragePort} to the
 * local filesystem backend, with nothing else in the app to distract from the
 * file feature.
 * </p>
 *
 * {@snippet :
 *
 * Dossier dossier = new Dossier(null, "DOS-1");
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The human-facing dossier reference (non-nullable).
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateStack
@GenerateDto(mode = GenerateDtoMode.NONE)
@StoreFile
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Dossier(@Nullable UUID id, @NotBlank String reference) {}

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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.StoreFile;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Dossier with file attachments, the showcase for {@code @StoreFile} and the
 * typed client's file methods.
 *
 * <p>
 * Alongside the full CRUD stack {@link GenerateStack} emits, {@link StoreFile}
 * generates a {@code DossierFileSubResourceController} exposing three attachment
 * endpoints under the dossier resource — {@code POST /dossiers/{id}/files} to
 * upload a multipart file, {@code GET /dossiers/{id}/files/{fileId}} to stream it
 * back, and {@code DELETE /dossiers/{id}/files/{fileId}} to remove it —
 * persisting only the metadata row while the bytes cross the vendor-neutral
 * {@code FileStoragePort} to whichever storage backend the deployment wires (the
 * local filesystem by default).
 * </p>
 *
 * <p>
 * {@link GenerateClient} additionally emits a {@code DossierClient} whose file
 * methods — {@code uploadFile}, {@code downloadFile}, {@code deleteFile} — call
 * those endpoints over the vendor-neutral {@code ClientTransport}, streaming the
 * bytes both ways so a consumer transfers attachments without hand-writing a
 * multipart request.
 * </p>
 *
 * <p>
 * The dossier's seal shows the server-computed attachments. {@code seal} holds
 * one PNG: {@link PngSignature} reads the bytes before anything is stored, so a
 * file that only claims to be a PNG is refused with {@code 415}, and an upload
 * replaces the previous seal, served without a file id at
 * {@code GET /dossiers/{id}/seal/current}. {@code sealPreview} is derived from
 * it: {@link SealPreviews} renders two thumbnails whenever a seal is stored, and
 * each is read by name at {@code GET /dossiers/{id}/sealPreview/variants/{variant}}
 * — no client can upload to it or delete from it.
 * </p>
 *
 * {@snippet :
 *
 * Dossier dossier = Dossier.builder().reference("DOS-1").build();
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The human-facing dossier reference.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateStack
@GenerateDto(mode = GenerateDtoMode.NONE)
@StoreFile(contentTypes = {
    "text/plain", "application/pdf"
}, maxSize = "1KB")
@StoreFile(name = "seal", contentTypes = "image/png", maxSize = "64KB", single = true, inspectors = PngSignature.class)
@StoreFile(name = "sealPreview", derivedFrom = "seal", derivation = SealPreviews.class)
@GenerateClient(service = "dossier")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Dossier(@Nullable UUID id, @NotBlank String reference) {}

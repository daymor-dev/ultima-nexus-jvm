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

import dev.daymor.ultimanexus.jvm.annotation.Derive;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.StoreFile;

/**
 * Episode entity showcasing audio renditions encoded in the background.
 *
 * <p>
 * An episode owns one uploaded recording ({@code audio}, any {@code audio/*} type, at most 50 MB) and the
 * {@code stream} attachment derived from it: {@link EpisodeStreams} declares the renditions with
 * {@code @AudioRenditions}, and {@code derive = Derive.IN_BACKGROUND} answers the upload at once and encodes
 * afterwards on the framework's job queue. A client polls
 * {@code GET /episodes/{id}/stream/derivation} until it answers {@code SUCCEEDED}, then reads
 * {@code …/stream/variants/stream.m4a}, with {@code Range} requests, as a player does. Bytes that are not audio
 * fail the derivation with no retry and leave the upload in place, readable at {@code …/audio/current}.
 * </p>
 *
 * {@snippet :
 *
 * Episode episode = new Episode(null, "Pilot");
 * }
 *
 * @param  id    The unique identifier.
 * @param  title The episode's title (non-nullable).
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack
@GenerateDto(mode = GenerateDtoMode.NONE)
@StoreFile(name = "audio", contentTypes = "audio/*", maxSize = "50MB", single = true)
@StoreFile(name = "stream", derivedFrom = "audio", derive = Derive.IN_BACKGROUND, derivation = EpisodeStreams.class)
public record Episode(@Nullable UUID id, @NotBlank String title) {

}

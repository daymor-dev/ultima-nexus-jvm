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

import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.annotation.AudioRendition;
import dev.daymor.ultimanexus.jvm.annotation.AudioRenditions;
import dev.daymor.ultimanexus.jvm.application.contract.file.AudioRenditionDerivation;
import dev.daymor.ultimanexus.jvm.application.contract.file.AudioRenditionPort;

/**
 * Encodes an episode's uploaded audio into the streamable renditions a player downloads.
 *
 * <p>
 * Named by the derived {@code stream} attachment of {@link Episode}, which derives in the background: the upload
 * is answered once the audio is stored, and a job on the framework's queue runs the deployment's ffmpeg to write
 * {@code stream.m4a} (stereo AAC at 128 kbit/s) and {@code preview.m4a} (mono AAC at 48 kbit/s), both MP4 with the
 * index at the front so a player starts from the first bytes of a ranged download.
 * </p>
 *
 * {@snippet :
 *
 * @StoreFile(name = "stream", derivedFrom = "audio", derive = Derive.IN_BACKGROUND, derivation = EpisodeStreams.class)
 * }
 *
 * @author Malcolm Rozé
 * @see    Episode
 * @since  0.9.0
 */
@Component
@AudioRenditions({
    @AudioRendition(name = EpisodeStreams.STREAM, bitrateKbps = EpisodeStreams.STREAM_KBPS),
    @AudioRendition(name = EpisodeStreams.PREVIEW, bitrateKbps = EpisodeStreams.PREVIEW_KBPS, channels = 1)
})
public class EpisodeStreams extends AudioRenditionDerivation {

    /** The full-quality rendition's name; it is read as {@code stream.m4a}. */
    public static final String STREAM = "stream";

    /** The small rendition's name; it is read as {@code preview.m4a}. */
    public static final String PREVIEW = "preview";

    /** The bitrate of the full-quality rendition, in kilobits per second. */
    static final int STREAM_KBPS = 128;

    /** The bitrate of the small rendition, in kilobits per second. */
    static final int PREVIEW_KBPS = 48;

    /**
     * Creates the derivation.
     *
     * @param renderer the deployment's audio renderer.
     */
    public EpisodeStreams(final AudioRenditionPort renderer) {

        super(renderer);
    }
}

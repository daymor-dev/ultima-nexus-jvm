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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * The audio codec a rendition of an {@link AudioRenditions audio attachment} is encoded with.
 *
 * <p>
 * One codec today, named so a declaration says what it produces and a later codec is an addition, not a
 * change of meaning.
 * </p>
 *
 * {@snippet :
 * // Declaration
 * @AudioRendition(name = "stream", codec = AudioCodec.AAC, container = AudioContainer.MP4)
 * }
 *
 * @author Malcolm Rozé
 * @see    AudioRendition
 * @since  0.9.0
 */
public enum AudioCodec {

    /**
     * AAC-LC, the codec every phone, browser and car stereo decodes in hardware; encoded with ffmpeg's own
     * native AAC encoder, which needs no optional library.
     */
    AAC
}

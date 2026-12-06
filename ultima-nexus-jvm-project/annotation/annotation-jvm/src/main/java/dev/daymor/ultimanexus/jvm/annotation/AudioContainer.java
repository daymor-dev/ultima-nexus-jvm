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
 * The container a rendition of an {@link AudioRenditions audio attachment} is written in.
 *
 * <p>
 * Each container carries the file extension its renditions are named with and the media type they are
 * served as, so the name a screen asks for and the type the download answers with are written in one
 * place.
 * </p>
 *
 * {@snippet :
 * // Declaration
 * @AudioRendition(name = "stream", container = AudioContainer.MP4)
 * }
 *
 * @author Malcolm Rozé
 * @see    AudioRendition
 * @since  0.9.0
 */
public enum AudioContainer {

    /**
     * MP4 with the index at the front of the file ({@code +faststart}), so a player starts and seeks after
     * reading the first few kilobytes of a byte-range download instead of fetching the end of the file
     * first.
     */
    MP4("m4a", "audio/mp4");

    /** The file extension renditions in this container are named with. */
    private final String suffix;

    /** The media type renditions in this container are served as. */
    private final String mediaType;

    AudioContainer(final String fileExtension, final String contentType) {

        this.suffix = fileExtension;
        this.mediaType = contentType;
    }

    /**
     * The file extension renditions in this container are named with, without its dot.
     *
     * @return the extension, such as {@code m4a}.
     */
    public String fileExtension() {

        return suffix;
    }

    /**
     * The media type renditions in this container are served as.
     *
     * @return the media type, such as {@code audio/mp4}.
     */
    public String contentType() {

        return mediaType;
    }

    /**
     * The name of the rendition called {@code name}, which is also the variant it is read by.
     *
     * @param  name the rendition's declared name.
     * @return      the name with this container's extension, such as {@code stream.m4a}.
     */
    public String variantName(final String name) {

        return name + '.' + suffix;
    }
}

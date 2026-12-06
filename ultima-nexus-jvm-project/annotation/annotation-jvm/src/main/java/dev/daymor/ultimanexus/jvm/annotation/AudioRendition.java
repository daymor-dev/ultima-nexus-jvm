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

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * One streamable rendition of an uploaded audio file: its name, codec, container and encoding settings.
 *
 * <p>
 * Written inside {@link AudioRenditions}. The rendition is read by {@link AudioContainer#variantName its
 * name with the container's extension}, at {@code GET …/{id}/<attachment>/variants/stream.m4a}. Every
 * value is validated when the renditions are read, so a declaration that cannot be encoded fails the
 * application's start rather than an upload.
 * </p>
 *
 * {@snippet :
 * // Declaration
 * @AudioRendition(name = "stream", bitrateKbps = 128, channels = 2, maxSampleRate = 48_000)
 * }
 *
 * @author Malcolm Rozé
 * @see    AudioRenditions
 * @since  0.9.0
 */
@Target({})
@Retention(RetentionPolicy.RUNTIME)
public @interface AudioRendition {

    /**
     * The form a {@link #name()} is written in: lower-case letters, digits, hyphen and underscore, starting
     * with a letter or a digit, at most 32 characters. It becomes a path segment and a download name, so
     * nothing else is accepted.
     */
    String NAME_PATTERN = "[a-z0-9][a-z0-9_-]{0,31}";

    /**
     * The bitrate encoded unless another is declared: transparent for most music in AAC-LC and about a
     * quarter of the size of the lossless source.
     */
    int DEFAULT_BITRATE_KBPS = 128;

    /** The lowest bitrate accepted. */
    int MIN_BITRATE_KBPS = 32;

    /** The highest bitrate accepted. */
    int MAX_BITRATE_KBPS = 512;

    /**
     * The highest sample rate kept unless another is declared: the highest rate every hardware AAC decoder
     * is required to handle.
     */
    int DEFAULT_MAX_SAMPLE_RATE = 48_000;

    /** The lowest sample rate ceiling accepted. */
    int MIN_SAMPLE_RATE = 8_000;

    /**
     * The rendition's name, which is also the variant it is read by once the container's extension is
     * added.
     *
     * @return the name, matching {@link #NAME_PATTERN}; distinct among one attachment's renditions.
     */
    String name();

    /**
     * The codec to encode with.
     *
     * @return the codec; AAC by default.
     */
    AudioCodec codec() default AudioCodec.AAC;

    /**
     * The container to write.
     *
     * @return the container; MP4 by default.
     */
    AudioContainer container() default AudioContainer.MP4;

    /**
     * The target bitrate in kilobits per second.
     *
     * @return the bitrate, from {@value #MIN_BITRATE_KBPS} to {@value #MAX_BITRATE_KBPS}.
     */
    int bitrateKbps() default DEFAULT_BITRATE_KBPS;

    /**
     * The most channels kept: a source with more is down-mixed, one with fewer is never up-mixed.
     *
     * @return {@code 1} or {@code 2}; stereo by default.
     */
    int channels() default 2;

    /**
     * The highest sample rate kept: a source above it is resampled, one below it is left alone.
     *
     * @return the ceiling in hertz, from {@value #MIN_SAMPLE_RATE} to {@value #DEFAULT_MAX_SAMPLE_RATE}.
     */
    int maxSampleRate() default DEFAULT_MAX_SAMPLE_RATE;

    /**
     * Whether the source's tags (title, artist, and whatever else the file carries) are copied into the
     * rendition.
     *
     * <p>
     * Off by default: a rendition is served to everyone who can read the record, and a tag may hold what the
     * uploader never meant to publish.
     * </p>
     *
     * @return whether tags are carried across; {@code false} by default.
     */
    boolean keepMetadata() default false;

    /**
     * Whether a source that already is AAC, within the declared channels and sample rate, is copied into the
     * container instead of being encoded again.
     *
     * <p>
     * Copying avoids the generation loss of encoding lossy audio twice and costs almost no time, but the
     * rendition then keeps the source's own bitrate rather than {@link #bitrateKbps()}.
     * </p>
     *
     * @return whether to copy an AAC source; {@code false} by default.
     */
    boolean copyAac() default false;
}

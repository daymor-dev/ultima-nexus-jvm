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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

import dev.daymor.ultimanexus.jvm.annotation.AudioCodec;
import dev.daymor.ultimanexus.jvm.annotation.AudioContainer;
import dev.daymor.ultimanexus.jvm.annotation.AudioRendition;
import dev.daymor.ultimanexus.jvm.annotation.AudioRenditions;

/**
 * The set of audio renditions one attachment renders: their names, codec, container and encoding settings.
 *
 * <p>
 * What {@link AudioRenditions} declares, as the value an {@link AudioRenditionPort} renders. Each rendition
 * is named {@link Rendition#variant()} — {@code stream.m4a} — which is also the variant it is read by at
 * {@code GET …/{id}/<attachment>/variants/stream.m4a}. Every value is validated here, so a declaration that
 * cannot be encoded fails when the spec is built, not on an upload.
 * </p>
 *
 * {@snippet :
 *
 * AudioRenditionSpec spec = AudioRenditionSpec.of(TrackStreams.class);
 *
 * List<String> variants = spec.variants(); // [stream.m4a, preview.m4a]
 * }
 *
 * @param  renditions the renditions to produce, at least one, with distinct names, in the order returned.
 * @author            Malcolm Rozé
 * @see               AudioRenditionPort
 * @since             0.9.0
 */
public record AudioRenditionSpec(List<Rendition> renditions) {

    /** The most renditions one set renders: each is one more encode of the same upload. */
    public static final int MAX_RENDITIONS = 8;

    /** What a rendition name looks like. */
    private static final Pattern NAME = Pattern.compile(AudioRendition.NAME_PATTERN);

    /**
     * Canonical constructor refusing a set that could not be rendered or read back, and copying the list.
     *
     * @param renditions the renditions to produce.
     */
    public AudioRenditionSpec {

        renditions = List.copyOf(renditions);

        if (renditions.isEmpty() || renditions.size() > MAX_RENDITIONS) {

            throw new IllegalArgumentException(
                "An audio rendition set renders from 1 to " + MAX_RENDITIONS + " renditions: " + renditions.size());
        }
        final Set<String> seen = new HashSet<>();

        for (final Rendition rendition: renditions) {

            if (!seen.add(rendition.variant())) {

                throw new IllegalArgumentException("An audio rendition name is listed twice, so two renditions "
                    + "would share the name they are read by: "
                    + rendition.name());
            }
        }
    }

    /**
     * Returns the set a declaration describes.
     *
     * @param  declaration              the renditions as annotated.
     * @return                          the set.
     * @throws IllegalArgumentException when a rendition is invalid or the set is empty.
     */
    public static AudioRenditionSpec of(final AudioRenditions declaration) {

        return new AudioRenditionSpec(Arrays.stream(declaration.value())
            .map(rendition -> new Rendition(rendition.name(), rendition.codec(), rendition.container(),
                new Encoding(rendition.bitrateKbps(), rendition.channels(), rendition.maxSampleRate()),
                rendition.keepMetadata(), rendition.copyAac()))
            .toList());
    }

    /**
     * Returns the set a class declares with {@link AudioRenditions}, inherited ones included.
     *
     * @param  declaring                the class carrying the annotation, or inheriting it.
     * @return                          the set.
     * @throws IllegalArgumentException when the class carries no {@code AudioRenditions} or it is invalid.
     */
    public static AudioRenditionSpec of(final Class<?> declaring) {

        final AudioRenditions declaration = declaring.getAnnotation(AudioRenditions.class);

        if (declaration == null) {

            throw new IllegalArgumentException(
                declaring.getName() + " declares no @AudioRenditions, so it names no audio rendition to produce.");
        }

        return of(declaration);
    }

    /**
     * The names of every rendition, in order.
     *
     * @return the names, such as {@code [stream.m4a, preview.m4a]}.
     */
    public List<String> variants() {

        return renditions.stream().map(Rendition::variant).toList();
    }

    /**
     * One rendition to produce.
     *
     * @param  name         the declared name, matching {@link AudioRendition#NAME_PATTERN}.
     * @param  codec        the codec.
     * @param  container    the container.
     * @param  encoding     the bitrate, channels and sample rate.
     * @param  keepMetadata whether the source's tags are copied.
     * @param  copyAac      whether an AAC source within the limits is copied rather than encoded again.
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record Rendition(
        String name, AudioCodec codec, AudioContainer container, Encoding encoding, boolean keepMetadata,
        boolean copyAac) {

        /**
         * Canonical constructor refusing values ffmpeg would be handed unchecked.
         *
         * @param name         the declared name.
         * @param codec        the codec.
         * @param container    the container.
         * @param encoding     the encoding settings.
         * @param keepMetadata whether tags are copied.
         * @param copyAac      whether an AAC source is copied.
         */
        public Rendition {

            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(codec, "codec");
            Objects.requireNonNull(container, "container");
            Objects.requireNonNull(encoding, "encoding");

            if (!NAME.matcher(name).matches()) {

                throw new IllegalArgumentException(
                    "An audio rendition name matches " + AudioRendition.NAME_PATTERN + ": " + name);
            }
        }

        /**
         * The target bitrate.
         *
         * @return kilobits per second.
         */
        public int bitrateKbps() {

            return encoding.bitrateKbps();
        }

        /**
         * The most channels kept.
         *
         * @return {@code 1} or {@code 2}.
         */
        public int channels() {

            return encoding.channels();
        }

        /**
         * The highest sample rate kept.
         *
         * @return hertz.
         */
        public int maxSampleRate() {

            return encoding.maxSampleRate();
        }

        /**
         * The name the rendition is stored and read by.
         *
         * @return the name with the container's extension, such as {@code stream.m4a}.
         */
        public String variant() {

            return container.variantName(name);
        }
    }

    /**
     * The numbers an encode is made with.
     *
     * @param  bitrateKbps   the target bitrate in kilobits per second.
     * @param  channels      the most channels kept, {@code 1} or {@code 2}.
     * @param  maxSampleRate the highest sample rate kept, in hertz.
     * @author               Malcolm Rozé
     * @since                0.9.0
     */
    public record Encoding(int bitrateKbps, int channels, int maxSampleRate) {

        /** The most channels a rendition keeps. */
        private static final int MAX_CHANNELS = 2;

        /** Joins the two ends of a range in a message. */
        private static final String TO = " to ";

        /**
         * Canonical constructor refusing values ffmpeg would be handed unchecked.
         *
         * @param bitrateKbps   the target bitrate.
         * @param channels      the most channels kept.
         * @param maxSampleRate the highest sample rate kept.
         */
        public Encoding {

            if (bitrateKbps < AudioRendition.MIN_BITRATE_KBPS || bitrateKbps > AudioRendition.MAX_BITRATE_KBPS) {

                throw new IllegalArgumentException("An audio rendition bitrate is from "
                    + AudioRendition.MIN_BITRATE_KBPS
                    + TO
                    + AudioRendition.MAX_BITRATE_KBPS
                    + " kbit/s: "
                    + bitrateKbps);
            }

            if (channels < 1 || channels > MAX_CHANNELS) {

                throw new IllegalArgumentException("An audio rendition keeps 1 or 2 channels: " + channels);
            }

            if (maxSampleRate < AudioRendition.MIN_SAMPLE_RATE
                || maxSampleRate > AudioRendition.DEFAULT_MAX_SAMPLE_RATE) {

                throw new IllegalArgumentException("An audio rendition sample rate ceiling is from "
                    + AudioRendition.MIN_SAMPLE_RATE
                    + TO
                    + AudioRendition.DEFAULT_MAX_SAMPLE_RATE
                    + " Hz: "
                    + maxSampleRate);
            }
        }
    }
}

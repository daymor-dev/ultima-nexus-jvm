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

/**
 * The metadata keys an audio renderer reports on the {@linkplain DerivedFile#metadata() derived files} it returns.
 *
 * <p>
 * They reach the application with the stored files in {@link DerivedFilesStored}, so a listener can fill a record's
 * duration without probing the file again. Every value is text within {@link DerivedFile}'s bounds.
 * </p>
 *
 * {@snippet :
 *
 * Optional<String> seconds = stored.metadata(AudioMetadata.DURATION_SECONDS.key());
 * }
 *
 * @author Malcolm Rozé
 * @see    AudioRenditionPort
 * @since  0.9.0
 */
public enum AudioMetadata {

    /**
     * The playing time in seconds with three decimals, such as {@code 212.437}: the source's when the source says
     * how long it plays, otherwise the rendition's.
     */
    DURATION_SECONDS("durationSeconds"),

    /** The codec of the rendition, such as {@code aac}. */
    CODEC("codec"),

    /** The channel count of the rendition, such as {@code 2}. */
    CHANNELS("channels"),

    /** The sample rate of the rendition in hertz, such as {@code 44100}. */
    SAMPLE_RATE("sampleRate");

    /** The key the value is reported under. */
    private final String metadataKey;

    AudioMetadata(final String metadataKey) {

        this.metadataKey = metadataKey;
    }

    /**
     * The key the value is reported under.
     *
     * @return the key, such as {@code durationSeconds}.
     */
    public String key() {

        return metadataKey;
    }
}

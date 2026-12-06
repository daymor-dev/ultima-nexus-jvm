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

import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.annotation.AudioRenditions;

/**
 * A {@link FileDerivation} that renders the streamable audio renditions its class declares with
 * {@link AudioRenditions}.
 *
 * <p>
 * Subclass it, annotate the subclass and make it a bean; a derived {@code @StoreFile} then names it as its
 * {@code derivation}, usually with {@code derive = Derive.IN_BACKGROUND}. The derivation holds no state, hands
 * every upload to the application's {@link AudioRenditionPort}, and is a pure function of the stored source,
 * so a retried job, or the same file derived twice, yields the same renditions.
 * </p>
 *
 * {@snippet :
 *
 * @Component
 * @AudioRenditions(@AudioRendition(name = "stream"))
 * class TrackStreams extends AudioRenditionDerivation {
 *
 *     TrackStreams(AudioRenditionPort renderer) {
 *
 *         super(renderer);
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    AudioRenditionPort
 * @see    AudioRenditions
 * @since  0.9.0
 */
public class AudioRenditionDerivation implements FileDerivation {

    /** The name of the renderer argument, for the null check. */
    private static final String RENDERER = "renderer";

    /** Does the rendering. */
    private final AudioRenditionPort renderer;

    /** What to render. */
    private final AudioRenditionSpec renditionSpec;

    /**
     * Creates the derivation of the renditions its class declares.
     *
     * @param  renderer                 does the rendering.
     * @throws IllegalArgumentException when the class carries no valid {@link AudioRenditions}.
     */
    protected AudioRenditionDerivation(final AudioRenditionPort renderer) {

        this.renderer = Objects.requireNonNull(renderer, RENDERER);
        this.renditionSpec = AudioRenditionSpec.of(getClass());
    }

    /**
     * Creates the derivation of an explicit set, for a caller that builds it in code.
     *
     * @param renderer does the rendering.
     * @param spec     what to render.
     */
    public AudioRenditionDerivation(final AudioRenditionPort renderer, final AudioRenditionSpec spec) {

        this.renderer = Objects.requireNonNull(renderer, RENDERER);
        this.renditionSpec = Objects.requireNonNull(spec, "spec");
    }

    @Override
    public List<DerivedFile> derive(final UploadedFile source) {

        return DerivedFiles.distinctOrRelease(renderer.render(source, renditionSpec));
    }

    /**
     * What this derivation renders.
     *
     * @return the renditions.
     */
    public AudioRenditionSpec spec() {

        return renditionSpec;
    }
}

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

/**
 * Renders an uploaded audio file into the streamable renditions an {@link AudioRenditionSpec} describes.
 *
 * <p>
 * The seam between {@link AudioRenditionDerivation} and the audio tool the deployment runs. An implementation
 * checks that the bytes are audio, refuses one longer than it is willing to encode, then writes one
 * {@link DerivedFile} per rendition, in the spec's order, each named {@link AudioRenditionSpec.Rendition#variant()}
 * and typed with its container's media type.
 * </p>
 *
 * <p>
 * Failures are typed so the background job can tell a file that will never convert from a host that is not
 * ready: bytes that are not audio are refused with
 * {@link dev.daymor.ultimanexus.jvm.application.exception.UnsupportedFileTypeException} ({@code 415} on an
 * upload), any other refusal of the file — too long, too large once encoded, rejected by the encoder — with
 * {@link AudioRefusedException}; both fail a background job without a retry. A timeout, a tool that cannot be
 * started or an interruption is an {@link AudioUnavailableException}, which the queue retries.
 * </p>
 *
 * <p>
 * <strong>Blocking.</strong> Encoding is CPU work, so it is called on a worker thread, never on an event
 * loop.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    AudioRenditionSpec
 * @see    AudioRenditionDerivation
 * @since  0.9.0
 */
@FunctionalInterface
public interface AudioRenditionPort {

    /**
     * Renders the source into one file per rendition of the spec.
     *
     * @param  source           the audio about to be stored, or already stored, in the source attachment.
     * @param  spec             the renditions to produce.
     * @return                  one file per rendition, in the spec's order.
     * @throws RuntimeException {@code UnsupportedFileTypeException} for bytes that are not audio,
     *                          {@link AudioRefusedException} for a file refused for another reason,
     *                          {@link AudioUnavailableException} when the renderer could not finish.
     */
    List<DerivedFile> render(UploadedFile source, AudioRenditionSpec spec);
}

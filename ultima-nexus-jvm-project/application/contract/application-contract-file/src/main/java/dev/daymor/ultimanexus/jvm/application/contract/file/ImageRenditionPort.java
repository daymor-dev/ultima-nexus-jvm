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
 * Renders an uploaded image into the renditions an {@link ImageRenditionSpec} describes.
 *
 * <p>
 * The seam between the derivation the framework generates for an {@code @ImageRenditions} attachment and
 * the image tool the deployment runs. An implementation decodes the source once, then for each size crops
 * it to the spec's aspect, scales it so its longer side has exactly that many pixels — enlarging a smaller
 * source — drops every piece of metadata it carries, and encodes it in the spec's format at its quality.
 * It returns one {@link DerivedFile} per size, in the order of {@link ImageRenditionSpec#sizes()}, each
 * named {@link ImageRenditionSpec#variant(int)} and typed with the format's media type.
 * </p>
 *
 * <p>
 * Bytes that are not an image the implementation can decode — whatever content type they were uploaded
 * under — are refused with
 * {@link dev.daymor.ultimanexus.jvm.application.exception.UnsupportedFileTypeException}, which the upload
 * answers with {@code 415 Unsupported Media Type}, keeping nothing. A renderer that cannot run at all, such
 * as one whose tool is not installed, fails with any other exception: that is the deployment's fault, not
 * the upload's, and it is answered as a server error.
 * </p>
 *
 * <p>
 * <strong>Blocking.</strong> Decoding and encoding are CPU work, so it is called on a worker thread — on the
 * reactive stack the generated code moves derivations to a bounded pool — never on an event loop.
 * </p>
 *
 * {@snippet :
 *
 * List<DerivedFile> covers = renditions.render(upload, ImageRenditionSpec.of("1:1", ImageFormat.WEBP, 82, 144));
 *
 * DerivedFile small = covers.getFirst(); // 144.webp, image/webp, 144×144
 * }
 *
 * @author Malcolm Rozé
 * @see    ImageRenditionSpec
 * @see    FileDerivation
 * @since  0.9.0
 */
@FunctionalInterface
public interface ImageRenditionPort {

    /**
     * Renders the source into one file per size of the spec.
     *
     * @param  source           the image about to be stored in the source attachment.
     * @param  spec             the renditions to produce.
     * @return                  one file per size, in the spec's order, named by its variant.
     * @throws RuntimeException {@code UnsupportedFileTypeException} when the bytes are not a decodable image;
     *                          any other failure when the renderer itself cannot run.
     */
    List<DerivedFile> render(UploadedFile source, ImageRenditionSpec spec);
}

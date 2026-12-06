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
 * Computes the files of a derived attachment from the file stored in its source.
 *
 * <p>
 * Named by a derived attachment, {@code @StoreFile(derivedFrom = "artwork", derivation = …)}. Whenever
 * a file is stored in the source attachment — by the generated upload endpoint or by the generated
 * attachment service a server-side caller uses — the derivation runs <em>before</em> anything is
 * written, the framework then stores the source file, records it, stores each derived file and records
 * it against the same owner, and only then answers. A derivation that cannot read the source refuses
 * the upload by throwing
 * {@link dev.daymor.ultimanexus.jvm.application.exception.UnsupportedFileTypeException}: the answer is
 * {@code 415}, and neither the source nor any derived file is kept. An upload answered {@code 201} is
 * therefore one whose derived files exist.
 * </p>
 *
 * <p>
 * A derived attachment declared {@code derive = Derive.IN_BACKGROUND} calls the same derivation later, from a
 * durable background job: the upload is answered once the source is stored, and the job hands the derivation
 * the stored source. A refusal there fails the job without a retry, keeping the source; any other failure is
 * retried. Such a derivation may run more than once for one source, so it must not depend on running once.
 * </p>
 *
 * <p>
 * A returned {@link DerivedFile} may live on disk and carry a few bounded facts about itself (see
 * {@link DerivedFile#metadata()}); the framework streams it to the store, never reads it whole, and releases it
 * once stored or abandoned. In the background the facts reach the application in {@link DerivedFilesStored}.
 * </p>
 *
 * <p>
 * The files it returns replace the ones derived from the previous source file, because the source of a
 * derivation holds one file. Each is read by its {@link DerivedFile#name()}, so the names are distinct.
 * </p>
 *
 * <p>
 * <strong>Blocking.</strong> Deriving is CPU work, so an implementation is called on a worker thread —
 * on the reactive stack the generated code moves it to a bounded pool — never on an event loop.
 * </p>
 *
 * {@snippet :
 *
 * @Component
 * public class ArtworkRenditions implements FileDerivation {
 *
 *     @Override
 *     public List<DerivedFile> derive(final UploadedFile source) {
 *
 *         BufferedImage image = decode(source.readAllBytes());
 *
 *         return List.of(new DerivedFile("small.png", "image/png", scaled(image, 144)),
 *             new DerivedFile("large.png", "image/png", scaled(image, 512)));
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    DerivedFile
 * @see    FileContentInspector
 * @since  0.9.0
 */
@FunctionalInterface
public interface FileDerivation {

    /**
     * Computes the derived files from the source file.
     *
     * @param  source           the file about to be stored in the source attachment.
     * @return                  the derived files, each with a distinct name; empty when nothing is
     *                          derived from this source.
     * @throws RuntimeException when the source cannot be read; the upload is then refused with that
     *                          failure and nothing is stored.
     */
    List<DerivedFile> derive(UploadedFile source);
}

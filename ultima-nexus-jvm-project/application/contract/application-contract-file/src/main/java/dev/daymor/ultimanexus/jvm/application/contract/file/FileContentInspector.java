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
 * Checks an upload's bytes before anything of it is stored.
 *
 * <p>
 * The content type an upload declares is only what its sender said. The generated upload path accepts
 * it against the attachment's declared types and size first, then hands the file to every inspector the
 * attachment names in {@code @StoreFile(inspectors = …)}, in declaration order, before a byte reaches
 * the store. An inspector refuses by throwing
 * {@link dev.daymor.ultimanexus.jvm.application.exception.UnsupportedFileTypeException}, which answers
 * {@code 415 Unsupported Media Type}: nothing is stored and no row is inserted.
 * </p>
 *
 * <p>
 * <strong>Blocking.</strong> Reading and parsing bytes is CPU and I/O work, so an implementation is
 * called on a worker thread — on the reactive stack the generated code moves it to a bounded pool —
 * never on an event loop, which one large file would stall for every request it serves.
 * </p>
 *
 * {@snippet :
 *
 * @Component
 * public class PngSignature implements FileContentInspector {
 *
 *     private static final byte[] SIGNATURE = {
 *         (byte) 0x89, 'P', 'N', 'G'
 *     };
 *
 *     @Override
 *     public void inspect(final UploadedFile upload) {
 *
 *         byte[] head = Arrays.copyOf(upload.readAllBytes(), SIGNATURE.length);
 *
 *         if (!Arrays.equals(head, SIGNATURE)) {
 *
 *             throw new UnsupportedFileTypeException(upload.contentType(), List.of("image/png"));
 *         }
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    UploadedFile
 * @see    FileDerivation
 * @since  0.9.0
 */
@FunctionalInterface
public interface FileContentInspector {

    /**
     * Checks the upload, refusing it when its bytes are not what it claims to be.
     *
     * @param  upload           the file about to be stored.
     * @throws RuntimeException when the bytes are refused or the check itself fails; nothing is
     *                          then stored.
     */
    void inspect(UploadedFile upload);
}

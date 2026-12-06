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

import java.io.IOException;
import java.io.InputStream;

/**
 * Opens a file's content, as many times as it is asked to.
 *
 * <p>
 * An upload is read more than once before it is kept: an inspector checks its bytes, a derivation
 * reads it to compute other files, and the store writes it. Each of them opens its own stream, so none
 * depends on another having left a shared one at its start. A multipart part already buffered by the
 * web server, a byte array and a local file all reopen cheaply.
 * </p>
 *
 * {@snippet :
 *
 * FileSource source = () -> new ByteArrayInputStream(bytes);
 *
 * try (InputStream content = source.open()) {
 *
 *     content.transferTo(target);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    UploadedFile
 * @since  0.9.0
 */
@FunctionalInterface
public interface FileSource {

    /**
     * Opens a new stream over the whole content.
     *
     * @return             a stream positioned at the first byte, never {@code null}; the caller
     *                     closes it.
     * @throws IOException when the content cannot be opened.
     */
    InputStream open() throws IOException;
}

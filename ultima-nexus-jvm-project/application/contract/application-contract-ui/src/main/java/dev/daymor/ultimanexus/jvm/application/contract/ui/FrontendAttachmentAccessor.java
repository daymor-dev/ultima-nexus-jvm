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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;

/**
 * Lets a generated screen add a file to one of a record's attachments.
 *
 * <p>
 * The file-writing peer of {@link FrontendDataAccessor}: a Vaadin form and an htmx page offer an upload per
 * attachment clients may write to, and hand the file here. The generated implementation stores it the way
 * every other writer does — through the entity's generated attachment service in-process, or through the
 * typed client against a remote service — so the declared content types and size, the inspectors and the
 * derivations apply exactly as they do to an upload through the REST endpoint. An attachment the server
 * computes from another one is never offered.
 * </p>
 *
 * {@snippet :
 *
 * for (UiAttachment attachment: accessor.attachments()) {
 *
 *     // offer an upload for the attachment
 * }
 * accessor.attach(recordingId, "artwork", UploadedFile.ofBytes("cover.png", "image/png", bytes));
 * }
 *
 * @param  <I> the record's id type.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface FrontendAttachmentAccessor<I> {

    /**
     * The attachments a person may add a file to, in declaration order.
     *
     * @return the attachments, never empty for a generated accessor.
     */
    List<UiAttachment> attachments();

    /**
     * Stores a file on one of the record's attachments.
     *
     * @param id         the record's id.
     * @param attachment the attachment's name, one of {@link #attachments()}.
     * @param file       the file, whose content may be opened more than once.
     */
    void attach(I id, String attachment, UploadedFile file);
}

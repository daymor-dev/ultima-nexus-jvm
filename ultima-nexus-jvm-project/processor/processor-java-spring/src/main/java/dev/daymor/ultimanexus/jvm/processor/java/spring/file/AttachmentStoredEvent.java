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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * The statements a generated attachment service announces a stored file with, kept side by side for the
 * blocking and the non-blocking services so the announcement cannot differ between the stacks.
 *
 * {@snippet :
 *
 * method.addStatement(AttachmentStoredEvent.PUBLISH_FORMAT, "events", SpringFileClassNames.ATTACHMENT_STORED, "Track",
 *     "audio", "id", "sourceId", SpringFileClassNames.STORED_FILE, "upload", "upload", "upload");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
@SuppressWarnings("PMD.DataClass")
public final class AttachmentStoredEvent {

    /**
     * Publishes the announcement: the publisher field, the event type, the entity and attachment names, the owner
     * id and upload id variables, the stored-file type, then the upload variable three times — the recorded row is
     * {@code metadata}.
     */
    public static final String PUBLISH_FORMAT = "$N.publishEvent(new $T($S, $S, $N, $N, "
        + "new $T(metadata.getId(), $N.filename(), $N.contentType(), $N.size())))";

    /**
     * Publishes the announcement of a file whose content is identified by a checksum: the same arguments as
     * {@link #PUBLISH_FORMAT}, the announced file carrying the recorded row's checksum.
     */
    public static final String PUBLISH_CHECKSUMMED_FORMAT
        = PUBLISH_FORMAT.replace("$N.size())))", "$N.size(), metadata.getContentHash())))");

    /**
     * Announces the stored file at the end of a reactive write chain, once the row is recorded and current:
     * the publisher field, the event type, the entity and attachment names, the owner id and upload id
     * variables and the stored-file type — the write's own {@code fileId}, {@code filename}, {@code contentType}
     * and {@code storedLength} are in scope.
     */
    public static final String REACTIVE_PUBLISH_FORMAT = "\n    .doOnNext(row -> $N.publishEvent("
        + "new $T($S, $S, $N, $N, new $T(fileId, filename, contentType, storedLength.getAsLong()))))";

    /**
     * Announces the stored file of a deduplicating attachment at the end of a reactive write chain: the same
     * arguments as {@link #REACTIVE_PUBLISH_FORMAT}, the announced file carrying the recorded row's checksum.
     */
    public static final String REACTIVE_CHECKSUMMED_FORMAT = REACTIVE_PUBLISH_FORMAT
        .replace("storedLength.getAsLong()))))", "storedLength.getAsLong(), row.getContentHash()))))");

    private AttachmentStoredEvent() {

        // Not instantiable
    }
}

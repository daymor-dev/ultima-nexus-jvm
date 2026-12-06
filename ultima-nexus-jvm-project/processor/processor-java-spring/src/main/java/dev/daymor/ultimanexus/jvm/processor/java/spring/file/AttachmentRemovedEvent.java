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

import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * The expression a generated attachment service announces a removed file with, shared by the blocking and the
 * non-blocking services so the announcement cannot differ between the stacks.
 *
 * {@snippet :
 *
 * method.addStatement("$L", AttachmentRemovedEvent
 *     .publication(new AttachmentRemovedEvent.Names("events", "Track", "audio", "id", "removed", "BUCKET"), false));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
public final class AttachmentRemovedEvent {

    private AttachmentRemovedEvent() {

        // Not instantiable
    }

    /**
     * Publishes the announcement of a file removed from an attachment that records no checksum.
     *
     * @param  names the names the announcement is built from.
     * @return       the {@code publishEvent} call, without a trailing semicolon.
     */
    public static CodeBlock publication(final Names names) {

        return announcement(names, CodeBlock.of(""));
    }

    /**
     * Publishes the announcement of a file removed from a deduplicating attachment, carrying its checksum.
     *
     * @param  names the names the announcement is built from.
     * @return       the {@code publishEvent} call, without a trailing semicolon.
     */
    public static CodeBlock checksummedPublication(final Names names) {

        return announcement(names, CodeBlock.of(", $N.getContentHash()", names.row()));
    }

    private static CodeBlock announcement(final Names names, final CodeBlock checksum) {

        return CodeBlock.of(
            "$1N.publishEvent(new $2T($3S, $4S, $5N, $6N.getSourceId(), new $7T($6N.getId(), $6N.getFilename(), "
                + "$6N.getContentType(), $6N.getSize()$8L), new $9T($10N, $6N.getStorageKey())))",
            names.events(), SpringFileClassNames.ATTACHMENT_REMOVED, names.entity(), names.attachment(), names.owner(),
            names.row(), SpringFileClassNames.STORED_FILE, checksum, SpringFileClassNames.FILE_REF, names.bucket());
    }

    /**
     * The names an announcement is built from.
     *
     * @param events     the publisher field.
     * @param entity     the owning entity's simple name.
     * @param attachment the attachment's path segment.
     * @param owner      the owner id variable.
     * @param row        the variable holding the removed file's recorded row.
     * @param bucket     the bucket constant the attachment stores into.
     */
    public record Names(String events, String entity, String attachment, String owner, String row, String bucket) {

    }
}

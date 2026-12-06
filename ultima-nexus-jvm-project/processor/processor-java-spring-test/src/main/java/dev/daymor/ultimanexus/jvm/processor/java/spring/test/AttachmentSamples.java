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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

/**
 * The content type and file name a generated test uploads to an attachment.
 *
 * <p>
 * Shared by the REST attachment suite and the frontend suite, so both send what the attachment declares it
 * accepts. A declared wildcard is not a content type a request can carry, so it is resolved to a concrete one
 * the wildcard matches: sending {@code audio/*} verbatim is rejected as a malformed media type, which reads as
 * the endpoint refusing the upload rather than as the test asking wrongly.
 * </p>
 *
 * {@snippet :
 *
 * String type = AttachmentSamples.contentTypeFor("audio/*"); // "audio/mpeg"
 *
 * String name = AttachmentSamples.filenameFor(type);          // "attachment.mp3"
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AttachmentSamples {

    /** The suffix a wildcard content type ends with. */
    private static final String WILDCARD_SUFFIX = "/*";

    /** The base name every sample file carries. */
    private static final String BASE_NAME = "attachment";

    private AttachmentSamples() {

        // Not instantiable
    }

    /**
     * A concrete content type matching the declared one.
     *
     * @param  declared a declared content type, possibly a wildcard such as {@code image/*}.
     * @return          the declared type, or a concrete member of its family.
     */
    public static String contentTypeFor(final String declared) {

        if (!declared.endsWith(WILDCARD_SUFFIX)) {

            return declared;
        }
        final String family = declared.substring(0, declared.length() - WILDCARD_SUFFIX.length());

        return family + "/" + concreteSubtypeFor(family);
    }

    /**
     * The sample file's name for a content type.
     *
     * @param  contentType the content type sent.
     * @return             {@code attachment} with the type's usual extension, or none when it has no obvious one.
     */
    public static String filenameFor(final String contentType) {

        return BASE_NAME + extensionFor(contentType);
    }

    private static String concreteSubtypeFor(final String family) {

        return switch (family) {

            case "audio" -> "mpeg";
            case "image" -> "png";
            case "video" -> "mp4";
            case "text" -> "plain";
            // A family with no obvious member: the octet-stream subtype is accepted by a wildcard on
            // any family, and a store that inspects the bytes has none to disagree with here.
            default -> "octet-stream";
        };
    }

    private static String extensionFor(final String contentType) {

        return switch (contentType) {

            case "audio/mpeg" -> ".mp3";
            case "image/png" -> ".png";
            case "image/jpeg" -> ".jpg";
            case "video/mp4" -> ".mp4";
            case "application/pdf" -> ".pdf";
            case "text/plain" -> ".txt";
            // Deliberately extension-less rather than guessed: a wrong extension is a claim about the
            // bytes, and the content type is what the endpoint actually checks.
            default -> "";
        };
    }
}

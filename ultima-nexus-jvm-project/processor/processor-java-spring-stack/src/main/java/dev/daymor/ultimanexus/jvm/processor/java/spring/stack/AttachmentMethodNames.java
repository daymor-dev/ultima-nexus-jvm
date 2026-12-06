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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;

/**
 * The client method names of one {@code @StoreFile} attachment.
 *
 * <p>
 * Decided once, here, and read by everything that spells a call to an
 * attachment: the client planner that declares the methods and the screen
 * generators that call them. An entity's single unnamed attachment keeps the
 * plain names ({@code uploadFile}, {@code listFiles}); a named one carries its
 * name ({@code uploadArtworkFile}, {@code listArtworkFiles}). A caller that
 * spelled the plain names itself would call a method that does not exist the
 * moment the attachment it renders is a named one.
 * </p>
 *
 * {@snippet :
 * AttachmentMethodNames names = AttachmentMethodNames.of(artwork);
 *
 * names.upload(); // "uploadArtworkFile"
 * names.reference(); // "artworkFileUrl"
 * }
 *
 * @param  qualifier the capitalised attachment name, or empty for the default
 *                   attachment.
 * @author           Malcolm Rozé
 * @see              ClientFilePlanner
 * @since            0.9.0
 */
record AttachmentMethodNames(String qualifier) {

    /** The noun every attachment method name ends on. */
    private static final String FILE = "File";

    /** The verb every download method name starts with. */
    private static final String DOWNLOAD = "download";

    /** The word naming the one file of an attachment holding one. */
    private static final String CURRENT = "Current";

    /** The noun a derived file is addressed by. */
    private static final String VARIANT = "Variant";

    /** The noun the state of a background derivation is read by. */
    private static final String DERIVATION = "Derivation";

    /**
     * The names of the given attachment's methods.
     *
     * @param  attachment the declared attachment.
     * @return            its method names.
     */
    static AttachmentMethodNames of(final StoreFileConfig attachment) {

        if (attachment.isDefaultName()) {

            return new AttachmentMethodNames("");
        }
        final String name = attachment.name();

        return new AttachmentMethodNames(Character.toUpperCase(name.charAt(0)) + name.substring(1));
    }

    /**
     * The client type enumerating an image-renditions attachment's variants.
     *
     * @return the simple type name.
     */
    String variantType() {

        return qualifier + VARIANT;
    }

    /**
     * The multipart upload.
     *
     * @return the method name.
     */
    String upload() {

        return "upload" + qualifier + FILE;
    }

    /**
     * The listing of what is already attached.
     *
     * @return the method name.
     */
    String list() {

        return "list" + qualifier + FILE + 's';
    }

    /**
     * The listing of what is attached to many owners at once.
     *
     * @return the method name: {@code listFilesByOwners}, or {@code listArtworkFilesByOwners}.
     */
    String listByOwners() {

        return list() + "ByOwners";
    }

    /**
     * The streamed download.
     *
     * @return the method name.
     */
    String download() {

        return DOWNLOAD + qualifier + FILE;
    }

    /**
     * The removal of one attached file.
     *
     * @return the method name.
     */
    String delete() {

        return "delete" + qualifier + FILE;
    }

    /**
     * The resolve-only companion of the download.
     *
     * @return the method name: {@code fileUrl} for the default attachment,
     *         {@code artworkFileUrl} for one named {@code artwork}.
     */
    String reference() {

        return urlOf(qualifier + FILE);
    }

    /**
     * The download of the one file an attachment holding one file holds, needing no file id.
     *
     * @return the method name: {@code downloadCurrentFile}, or {@code downloadCurrentArtworkFile}.
     */
    String downloadCurrent() {

        return DOWNLOAD + CURRENT + qualifier + FILE;
    }

    /**
     * The resolve-only companion of the current-file download.
     *
     * @return the method name: {@code currentFileUrl}, or {@code currentArtworkFileUrl}.
     */
    String currentReference() {

        return urlOf(CURRENT + qualifier + FILE);
    }

    /**
     * The download of one derived file, by its variant name.
     *
     * @return the method name: {@code downloadVariant}, or {@code downloadArtworkRenditionVariant}.
     */
    String downloadVariant() {

        return DOWNLOAD + qualifier + VARIANT;
    }

    /**
     * The resolve-only companion of the variant download — the address an image component loads.
     *
     * @return the method name: {@code variantUrl}, or {@code artworkRenditionVariantUrl}.
     */
    String variantReference() {

        return urlOf(qualifier + VARIANT);
    }

    /**
     * The read of where the newest background derivation of the attachment stands.
     *
     * @return the method name: {@code derivation}, or {@code artworkBackdropDerivation}.
     */
    String derivation() {

        final String subject = qualifier + DERIVATION;

        return Character.toLowerCase(subject.charAt(0)) + subject.substring(1);
    }

    private static String urlOf(final String subject) {

        return Character.toLowerCase(subject.charAt(0)) + subject.substring(1) + "Url";
    }
}

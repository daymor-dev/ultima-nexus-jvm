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

package dev.daymor.ultimanexus.jvm.processor.common.storefile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dev.daymor.ultimanexus.jvm.annotation.Dedupe;
import dev.daymor.ultimanexus.jvm.annotation.Derive;

/**
 * Who writes an attachment's files, and how many it holds.
 *
 * <p>
 * An attachment is either <em>uploaded</em> — a client sends its files — or <em>derived</em> — the
 * server computes its files from another attachment of the same entity whenever that one is stored.
 * The two get different surfaces: a derived attachment has no upload and no delete endpoint, and its
 * files are addressed by name rather than only by id. {@link #single()} is orthogonal: an attachment
 * holding one file replaces it on every upload and gains a read that needs no file id.
 * </p>
 *
 * <p>
 * A derived attachment's files come either from a hand-written {@link #derivation()} bean or, for
 * {@link #image() image renditions}, from a derivation the processor generates; exactly one of the two is
 * declared. {@link #derive()} says when they are computed: inside the upload of the source, or afterwards
 * as a background job.
 * </p>
 *
 * <p>
 * The class names are the fully-qualified names the declaration referenced, kept as strings because
 * the processor reads them off the source model, which holds no loaded classes.
 * </p>
 *
 * {@snippet :
 *
 * AttachmentRole role = AttachmentRole.derived("artwork", "com.example.ArtworkRenditions");
 *
 * boolean derived = role.isDerived(); // true
 * }
 *
 * @param  single      whether the attachment holds one file, replaced by every upload.
 * @param  derivedFrom the source attachment's name; empty when the attachment is uploaded.
 * @param  derivation  the fully-qualified name of the bean computing the files; empty when the
 *                     attachment is uploaded.
 * @param  inspectors  the fully-qualified names of the beans checking an upload's bytes before it is
 *                     stored, in the order they run; empty when none does.
 * @param  image       the image renditions a derived attachment renders instead of naming a derivation;
 *                     {@link ImageRenditionConfig#absent()} when it declares none.
 * @param  derive      when a derived attachment's files are computed; {@link Derive#ON_UPLOAD} unless
 *                     declared otherwise.
 * @param  dedupe      whether files with identical bytes share one stored object; {@link Dedupe#NONE} unless
 *                     declared otherwise.
 * @author             Malcolm Rozé
 * @see                StoreFileConfig
 * @since              0.9.0
 */
public record AttachmentRole(
    boolean single, String derivedFrom, String derivation, List<String> inspectors, ImageRenditionConfig image,
    Derive derive, Dedupe dedupe) {

    /** The role of an attachment that declares none of the server-side members. */
    private static final AttachmentRole PLAIN = new AttachmentRole(false, "", "", List.of());

    /**
     * Canonical constructor applying an order-preserving defensive copy of the inspectors.
     *
     * @param single      whether the attachment holds one file.
     * @param derivedFrom the source attachment's name, or empty.
     * @param derivation  the derivation bean's name, or empty.
     * @param inspectors  the inspector beans' names, in running order.
     * @param image       the image renditions, or the absent configuration.
     * @param derive      when a derived attachment's files are computed.
     * @param dedupe      whether identical content is stored once.
     */
    public AttachmentRole {

        inspectors = Collections.unmodifiableList(new ArrayList<>(inspectors));
    }

    /**
     * Creates the role of an attachment storing every upload as an object of its own.
     *
     * @param single      whether the attachment holds one file.
     * @param derivedFrom the source attachment's name, or empty.
     * @param derivation  the derivation bean's name, or empty.
     * @param inspectors  the inspector beans' names, in running order.
     * @param image       the image renditions, or the absent configuration.
     * @param derive      when a derived attachment's files are computed.
     */
    public AttachmentRole(
        final boolean single, final String derivedFrom, final String derivation, final List<String> inspectors,
        final ImageRenditionConfig image, final Derive derive) {

        this(single, derivedFrom, derivation, inspectors, image, derive, Dedupe.NONE);
    }

    /**
     * Creates the role of an attachment whose derived files, if any, are computed on upload.
     *
     * @param single      whether the attachment holds one file.
     * @param derivedFrom the source attachment's name, or empty.
     * @param derivation  the derivation bean's name, or empty.
     * @param inspectors  the inspector beans' names, in running order.
     * @param image       the image renditions, or the absent configuration.
     */
    public AttachmentRole(
        final boolean single, final String derivedFrom, final String derivation, final List<String> inspectors,
        final ImageRenditionConfig image) {

        this(single, derivedFrom, derivation, inspectors, image, Derive.ON_UPLOAD, Dedupe.NONE);
    }

    /**
     * Creates the role of an attachment declaring no image renditions.
     *
     * @param single      whether the attachment holds one file.
     * @param derivedFrom the source attachment's name, or empty.
     * @param derivation  the derivation bean's name, or empty.
     * @param inspectors  the inspector beans' names, in running order.
     */
    public AttachmentRole(
        final boolean single, final String derivedFrom, final String derivation, final List<String> inspectors) {

        this(single, derivedFrom, derivation, inspectors, ImageRenditionConfig.absent(), Derive.ON_UPLOAD, Dedupe.NONE);
    }

    /**
     * Returns the role of an attachment clients upload any number of files to, unchecked.
     *
     * @return the plain uploaded role, never {@code null}.
     */
    public static AttachmentRole uploaded() {

        return PLAIN;
    }

    /**
     * Returns the role of an attachment the server computes from another one.
     *
     * @param  source     the source attachment's name.
     * @param  derivation the fully-qualified name of the derivation bean.
     * @return            the derived role.
     */
    public static AttachmentRole derived(final String source, final String derivation) {

        return new AttachmentRole(false, source, derivation, List.of());
    }

    /**
     * Returns the role of an attachment rendering image renditions of another one.
     *
     * {@snippet :
     *
     * AttachmentRole role = AttachmentRole.imageRenditions("cover",
     *     ImageRenditionConfig.of("1:1", List.of(144, 512), ImageFormat.WEBP, 82));
     * }
     *
     * @param  source the source attachment's name.
     * @param  image  the renditions it renders.
     * @return        the derived role.
     */
    public static AttachmentRole imageRenditions(final String source, final ImageRenditionConfig image) {

        return new AttachmentRole(false, source, "", List.of(), image);
    }

    /**
     * Returns the same role, storing identical content once as the given policy says.
     *
     * {@snippet :
     *
     * AttachmentRole role = AttachmentRole.uploaded().deduplicatedBy(Dedupe.CHECKSUM);
     * }
     *
     * @param  policy whether identical content is stored once.
     * @return        the role.
     */
    public AttachmentRole deduplicatedBy(final Dedupe policy) {

        return new AttachmentRole(single, derivedFrom, derivation, inspectors, image, derive, policy);
    }

    /**
     * Whether files with identical bytes share one stored object.
     *
     * @return {@code true} when the attachment declares {@code dedupe = Dedupe.CHECKSUM}.
     */
    public boolean deduplicates() {

        return dedupe == Dedupe.CHECKSUM;
    }

    /**
     * Whether the server computes this attachment's files.
     *
     * @return {@code true} when the attachment names a source.
     */
    public boolean isDerived() {

        return !derivedFrom.isEmpty();
    }

    /**
     * Returns the same role, its derived files computed as the given timing says.
     *
     * {@snippet :
     *
     * AttachmentRole background
     *     = AttachmentRole.derived("video", "com.example.VideoPoster").derivedWhen(Derive.IN_BACKGROUND);
     * }
     *
     * @param  timing when the derived files are computed.
     * @return        the role.
     */
    public AttachmentRole derivedWhen(final Derive timing) {

        return new AttachmentRole(single, derivedFrom, derivation, inspectors, image, timing, dedupe);
    }

    /**
     * Whether the server computes this attachment's files after the upload of its source is answered.
     *
     * <p>
     * Only a derived attachment derives at all, so a timing declared on an uploaded one reads as
     * {@code false} here; the processor reports that declaration as an error rather than ignoring it.
     * </p>
     *
     * @return {@code true} when the attachment is derived and declares {@code derive = Derive.IN_BACKGROUND}.
     */
    public boolean isDerivedInBackground() {

        return isDerived() && derive == Derive.IN_BACKGROUND;
    }

    /**
     * Whether the attachment renders image renditions through a generated derivation.
     *
     * <p>
     * The question a generator asks before treating an attachment's files as images of known sizes — a
     * screen drawing a thumbnail, a client offering its variants by name — rather than as files of a
     * hand-written derivation it knows nothing about.
     * </p>
     *
     * @return {@code true} when {@code image = @ImageRenditions(…)} is declared.
     */
    public boolean isImageRenditions() {

        return image.declared();
    }

    /**
     * Whether an upload's bytes are read before they are stored.
     *
     * <p>
     * Only the inspectors decide this on their own; an attachment others derive from is read as well,
     * which only the full set of declarations can tell — see {@link StoreFileConfigs#isExamined}.
     * </p>
     *
     * @return {@code true} when at least one inspector is declared.
     */
    public boolean isInspected() {

        return !inspectors.isEmpty();
    }
}

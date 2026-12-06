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
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Every attachment an entity declares, in declaration order.
 *
 * <p>
 * An entity may declare several {@code @StoreFile} attachments of different kinds — a track
 * carrying both its audio and its cover art needs two, one accepting a large audio file and the
 * other a small image. This is the resolved list, and it is the type every emitter should read:
 * {@link #firstUploadable()} exists for the emitters that still handle one attachment, and returning
 * the <em>first</em> rather than the only one is what keeps them correct-but-partial instead of wrong.
 * </p>
 *
 * <p>
 * Iteration order is the declaration order, deliberately: it decides the order artefacts are
 * emitted in, and an unspecified order would make generated sources differ between builds.
 * </p>
 *
 * {@snippet :
 * StoreFileConfigs attachments = SourceStoreFileConfigReader.readAll(sourceType);
 *
 * for (StoreFileConfig attachment: attachments) {
 *
 *     // emit the metadata table, repository and endpoints for this attachment
 * }
 * }
 *
 * @param  all the declared attachments, in declaration order; empty when none is declared.
 * @author     Malcolm Rozé
 * @see        StoreFileConfig
 * @since      0.9.0
 */
public record StoreFileConfigs(List<StoreFileConfig> all) implements Iterable<StoreFileConfig> {

    /** The empty set of attachments, for an entity declaring none. */
    private static final StoreFileConfigs NONE = new StoreFileConfigs(List.of());

    /**
     * Canonical constructor applying an order-preserving defensive copy.
     *
     * @param all the declared attachments.
     */
    public StoreFileConfigs {

        all = Collections.unmodifiableList(new ArrayList<>(all));
    }

    /**
     * Returns the empty set, for an entity declaring no attachment.
     *
     * @return the empty set, never {@code null}.
     */
    public static StoreFileConfigs none() {

        return NONE;
    }

    /**
     * Returns the set holding one attachment.
     *
     * @param  only the single attachment.
     * @return      the set.
     */
    public static StoreFileConfigs of(final StoreFileConfig only) {

        return new StoreFileConfigs(List.of(only));
    }

    /**
     * Whether the entity declares any attachment at all.
     *
     * @return whether anything is declared.
     */
    public boolean enabled() {

        return !all.isEmpty();
    }

    /**
     * Whether more than one attachment is declared.
     *
     * @return whether the entity carries several attachments.
     */
    public boolean isMultiple() {

        return all.size() > 1;
    }

    /**
     * The first declared attachment clients upload to, or the disabled config when there is none.
     *
     * <p>
     * For a caller that handles one attachment — a generated screen offering an upload control, a
     * generated test uploading a probe file. A derived attachment is skipped because no client can
     * write it: a caller handed one would offer an upload the server refuses. It answers the disabled
     * config rather than throwing, so such a caller behaves exactly as it did before attachments could
     * repeat; what it does not do is see the second attachment, which is a gap rather than a defect
     * and is visible as one.
     * </p>
     *
     * @return the first uploadable attachment, or {@link StoreFileConfig#disabled()}.
     */
    public StoreFileConfig firstUploadable() {

        return all.stream().filter(StoreFileConfig::isUploadable).findFirst().orElseGet(StoreFileConfig::disabled);
    }

    /**
     * The attachments clients upload to, in declaration order.
     *
     * <p>
     * A derived attachment is left out: only the server writes it, so a screen offering it an upload
     * control would offer one the server refuses.
     * </p>
     *
     * @return the uploadable attachments; empty when none is declared.
     */
    public List<StoreFileConfig> uploadable() {

        return all.stream().filter(StoreFileConfig::isUploadable).toList();
    }

    /**
     * The attachments computed from the named one, in declaration order.
     *
     * @param  source the source attachment's name.
     * @return        the attachments declaring {@code derivedFrom = source}; empty when none does.
     */
    public List<StoreFileConfig> derivedFrom(final String source) {

        return all.stream().filter(attachment -> attachment.role().derivedFrom().equals(source)).toList();
    }

    /**
     * Whether a new upload to the attachment makes earlier files give way.
     *
     * <p>
     * True when the attachment holds one file, or when files are derived from it: the derived files follow
     * the latest upload. Such an attachment keeps, per owner, which upload is current; the database decides
     * it, so two overlapping uploads leave the later of the two, never neither.
     * </p>
     *
     * @param  attachment one of these attachments, uploaded rather than derived.
     * @return            whether it keeps a current upload per owner.
     */
    public boolean keepsCurrent(final StoreFileConfig attachment) {

        return attachment.isUploadable() && (attachment.role().single() || !derivedFrom(attachment.name()).isEmpty());
    }

    /**
     * Whether an upload to the attachment is read before it is stored.
     *
     * <p>
     * True when an inspector checks its bytes or another attachment is computed from it on upload: both read
     * the whole upload before anything is written, which is what lets a refusal store nothing. An attachment
     * derived from it in the background reads the stored file later, so it does not make the upload read
     * first.
     * </p>
     *
     * @param  attachment one of these attachments.
     * @return            whether its uploads are read before being stored.
     */
    public boolean isExamined(final StoreFileConfig attachment) {

        return attachment.role().isInspected()
            || derivedFrom(attachment.name()).stream().anyMatch(derived -> !derived.role().isDerivedInBackground());
    }

    /**
     * Whether the attachment's files are ever read whole: before they are stored, or afterwards to derive
     * other attachments from them in the background.
     *
     * <p>
     * Such an attachment must bound its uploads, since a whole read of an unbounded file is a way to exhaust
     * the server, wherever the read happens.
     * </p>
     *
     * @param  attachment one of these attachments.
     * @return            whether its files are read whole.
     */
    public boolean isReadWhole(final StoreFileConfig attachment) {

        return attachment.role().isInspected() || !derivedFrom(attachment.name()).isEmpty();
    }

    /**
     * The first attachment clients upload to whose uploads are stored as sent — neither inspected nor
     * derived from.
     *
     * <p>
     * For a caller that uploads content it made up, such as a generated test: an inspector or a
     * derivation reads the bytes and refuses what is not the file it expects — a derivation rendering
     * images refuses bytes that are no image, on upload or in a background job that would then fail — so
     * arbitrary content can only be sent to an attachment that stores it as sent.
     * </p>
     *
     * {@snippet :
     *
     * StoreFileConfig exercised = attachments.firstUnexamined();
     * }
     *
     * @return the attachment, or the disabled config when every uploadable one is examined.
     */
    public StoreFileConfig firstUnexamined() {

        return all.stream()
            .filter(attachment -> attachment.isUploadable() && !isReadWhole(attachment))
            .findFirst()
            .orElseGet(StoreFileConfig::disabled);
    }

    /**
     * The record's picture: the first attachment declaring image renditions, paired with the attachment
     * it is derived from.
     *
     * <p>
     * The first, because a screen shows one picture per record — a thumbnail in a list row, a larger
     * one on the detail — and declaration order is the author's statement of which one that is.
     * </p>
     *
     * {@snippet :
     *
     * Optional<ImageRenditionSet> picture = attachments.firstImageRenditionSet();
     * }
     *
     * @return the picture, or empty when no attachment declares image renditions.
     */
    public Optional<ImageRenditionSet> firstImageRenditionSet() {

        return all.stream()
            .filter(attachment -> attachment.enabled() && attachment.role().isImageRenditions())
            .findFirst()
            .flatMap(renditions -> named(renditions.role().derivedFrom())
                .map(source -> new ImageRenditionSet(source, renditions)));
    }

    /**
     * The attachment with that name.
     *
     * @param  name the attachment name.
     * @return      the attachment, or empty when none carries that name.
     */
    public Optional<StoreFileConfig> named(final String name) {

        return all.stream().filter(attachment -> attachment.name().equals(name)).findFirst();
    }

    /**
     * The names declared more than once.
     *
     * <p>
     * Two attachments resolving to one name would generate two endpoints at one path, and the
     * second would be unreachable — so this is rejected rather than reported, and the caller needs
     * the offending names to say which.
     * </p>
     *
     * @return the duplicated names, in declaration order; empty when every name is distinct.
     */
    public List<String> duplicatedNames() {

        final Set<String> seen = new LinkedHashSet<>();
        final Set<String> duplicated = new LinkedHashSet<>();

        for (final StoreFileConfig attachment: all) {

            if (!seen.add(attachment.name())) {

                duplicated.add(attachment.name());
            }
        }

        return List.copyOf(duplicated);
    }

    @Override
    public Iterator<StoreFileConfig> iterator() {

        return all.iterator();
    }
}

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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.ImageRenditions;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.ImageRenditionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

/**
 * The rules an attachment declaring {@code image = @ImageRenditions(…)} must follow.
 *
 * <p>
 * Each stops a declaration that would compile and then fail on the first upload, or never render at all:
 * </p>
 * <ul>
 * <li>Image renditions are computed from another attachment, so they need {@code derivedFrom}, and they
 * are the generated alternative to a hand-written derivation, so they cannot name one as well.</li>
 * <li>The source accepts raster images only: every declared content type is a concrete {@code image/…}
 * type other than {@code image/svg+xml}, which is a drawing rather than pixels. An attachment accepting
 * any type, or {@code image/*}, would store an upload the renderer then refuses.</li>
 * <li>The sizes are present, positive and distinct: two equal sizes would store two files under one
 * variant name, and only one could ever be read.</li>
 * <li>The aspect, when written, is {@code width:height} in whole positive numbers.</li>
 * </ul>
 *
 * {@snippet :
 *
 * List<String> violations = ImageRenditionRules.violationsOf(attachment, attachments);
 * }
 *
 * @author Malcolm Rozé
 * @see    AttachmentShapePrecondition
 * @since  0.9.0
 */
final class ImageRenditionRules {

    /** The prefix every raster content type starts with. */
    private static final String IMAGE_TYPE_PREFIX = "image/";

    /** The image type that is a drawing, not pixels. */
    private static final String SVG_TYPE = "image/svg+xml";

    /** The wildcard subtype, which admits the drawing type too. */
    private static final String WILDCARD_SUBTYPE = "*";

    /** Opens every diagnostic, naming the attachment it is about. */
    private static final String PREFIX = "@StoreFile(name = \"";

    /** Closes the attachment name and introduces the member at fault. */
    private static final String IMAGE = "\") declares image renditions ";

    /** How a well-formed declaration looks, for the diagnostics to show. */
    private static final String EXAMPLE = "image = @ImageRenditions(aspect = \"1:1\", sizes = {144, 512})";

    private ImageRenditionRules() {

        // Not instantiable
    }

    /**
     * Returns every rule the attachment's image renditions break.
     *
     * @param  attachment  one of the entity's attachments.
     * @param  attachments all of them, to find the source.
     * @return             one diagnostic per broken rule; empty when the attachment declares no renditions or
     *                     breaks none.
     */
    static List<String> violationsOf(final StoreFileConfig attachment, final StoreFileConfigs attachments) {

        final ImageRenditionConfig image = attachment.role().image();

        if (!image.declared()) {

            return List.of();
        }
        final List<String> violations = new ArrayList<>();
        placementViolation(attachment).ifPresent(violations::add);
        sourceViolation(attachment, attachments).ifPresent(violations::add);
        violations.addAll(sizeViolations(attachment, image));
        aspectViolation(attachment, image).ifPresent(violations::add);

        return violations;
    }

    private static Optional<String> placementViolation(final StoreFileConfig attachment) {

        if (!attachment.role().isDerived()) {

            return Optional.of(about(attachment)
                + "but is not derived from anything, so nothing would ever be rendered. Add "
                + "derivedFrom = \"<source attachment>\" naming the attachment the image is uploaded to.");
        }

        if (!attachment.role().derivation().isEmpty()) {

            return Optional.of(about(attachment)
                + "and also names a derivation. The renditions are rendered by a generated derivation, so "
                + "declare one or the other: remove derivation, or remove image.");
        }

        return Optional.empty();
    }

    private static
        Optional<String> sourceViolation(final StoreFileConfig attachment, final StoreFileConfigs attachments) {

        final Optional<StoreFileConfig> source = attachments.named(attachment.role().derivedFrom());

        if (source.isEmpty()) {

            return Optional.empty();
        }
        final List<String> accepted = source.get().contentTypes();
        final List<String> notRaster = accepted.stream().filter(type -> !isRaster(type)).toList();

        if (accepted.isEmpty() || !notRaster.isEmpty()) {

            return Optional.of(about(attachment)
                + "of \""
                + source.get().name()
                + "\", which accepts "
                + acceptedDescription(notRaster)
                + ". Renditions are decoded from raster images only, so an upload of any other type would be "
                + "stored and then refused. List the raster types it accepts, for example "
                + "contentTypes = {\"image/png\", \"image/jpeg\", \"image/webp\"}.");
        }

        return Optional.empty();
    }

    private static List<String> sizeViolations(final StoreFileConfig attachment, final ImageRenditionConfig image) {

        final List<String> violations = new ArrayList<>();

        if (image.sizes().isEmpty()) {

            violations
                .add(about(attachment) + "without a size, so none would be rendered. List them, " + EXAMPLE + '.');
        }
        final List<Integer> notPositive = image.sizes().stream().filter(size -> size <= 0).toList();

        if (!notPositive.isEmpty()) {

            violations.add(about(attachment)
                + "with sizes that are not a positive number of pixels: "
                + notPositive
                + ". Each size is the length of the rendition's longer side.");
        }
        final List<Integer> repeated = repeatedSizes(image.sizes());

        if (!repeated.isEmpty()) {

            violations.add(about(attachment)
                + "listing sizes more than once: "
                + repeated
                + ". Each size names one stored file, such as "
                + image.format().variantName(repeated.getFirst())
                + ", so a repeated size could only ever be read once. List each size once.");
        }

        return violations;
    }

    private static
        Optional<String> aspectViolation(final StoreFileConfig attachment, final ImageRenditionConfig image) {

        if (image.keepsAspect() || image.aspect().matches(ImageRenditions.ASPECT_PATTERN)) {

            return Optional.empty();
        }

        return Optional.of(about(attachment)
            + "with the aspect \""
            + image.aspect()
            + "\", which is not width:height in positive whole numbers. Write it as \"1:1\" or \"16:9\", or leave "
            + "it out to keep each image's own shape.");
    }

    private static boolean isRaster(final String contentType) {

        final String type = contentType.toLowerCase(Locale.ROOT).strip();

        return type.startsWith(IMAGE_TYPE_PREFIX) && !SVG_TYPE.equals(type) && !type.endsWith(WILDCARD_SUBTYPE);
    }

    private static String acceptedDescription(final List<String> notRaster) {

        if (notRaster.isEmpty()) {

            return "any content type";
        }

        return String.join(", ", notRaster);
    }

    private static List<Integer> repeatedSizes(final List<Integer> sizes) {

        final Set<Integer> seen = new HashSet<>();
        final Set<Integer> repeated = new LinkedHashSet<>();

        for (final Integer size: sizes) {

            if (!seen.add(size)) {

                repeated.add(size);
            }
        }

        return List.copyOf(repeated);
    }

    private static String about(final StoreFileConfig attachment) {

        return PREFIX + attachment.name() + IMAGE;
    }
}

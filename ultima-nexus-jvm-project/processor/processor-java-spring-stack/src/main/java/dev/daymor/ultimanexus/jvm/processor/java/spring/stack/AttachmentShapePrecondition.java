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
import java.util.List;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentRole;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.SourceStoreFileConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Validates the server-side members of an entity's attachments: derived attachments, their source,
 * and the attachments whose uploads are read before they are stored.
 *
 * <p>
 * Each rule stops a declaration that would generate something that compiles and misbehaves:
 * </p>
 * <ul>
 * <li>A derived attachment names a derivation, and a derivation belongs to a derived attachment —
 * without one of the two, nothing would ever write the files, or the bean would never be called.</li>
 * <li>The source is another uploaded attachment of the same entity, holding one file: the derived files
 * replace the ones derived before, which only means something when there is one file to derive from.</li>
 * <li>A derived attachment declares no content types, size, one-file rule, inspectors or dedupe: those describe
 * uploads, and nothing uploads to it.</li>
 * <li>An inspected attachment, and one others derive from, declares its maximum size: its bytes are
 * read whole — before they are stored, or afterwards by a background derivation — and an unbounded read is
 * a way to exhaust the server.</li>
 * <li>Image renditions follow the rules of {@code ImageRenditionRules}.</li>
 * </ul>
 *
 * {@snippet :
 *
 * boolean ok = AttachmentShapePrecondition.check(type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    AttachmentNamePrecondition
 * @see    BackgroundDerivationPrecondition
 * @since  0.9.0
 */
public final class AttachmentShapePrecondition {

    /** Opens every diagnostic, naming the attachment it is about. */
    private static final String PREFIX = "@StoreFile(name = \"";

    /** Introduces the source a derived attachment names. */
    private static final String DERIVED_FROM = "is derived from \"";

    /** Closes the attachment name in a diagnostic. */
    private static final String NAMED = "\") ";

    private AttachmentShapePrecondition() {

        // Not instantiable
    }

    /**
     * Verifies every attachment the type declares, reporting each violation.
     *
     * @param  type        the source entity declaration, for diagnostics.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when every attachment is well formed.
     */
    public static boolean check(final SourceType type, final SourceEnvironment environment) {

        final StoreFileConfigs attachments = SourceStoreFileConfigReader.readAll(type);
        final List<String> violations = new ArrayList<>();

        for (final StoreFileConfig attachment: attachments) {

            violations.addAll(violationsOf(attachment, attachments));
        }

        for (final String violation: violations) {

            environment.error(violation, type);
        }

        return violations.isEmpty();
    }

    private static List<String> violationsOf(final StoreFileConfig attachment, final StoreFileConfigs attachments) {

        final List<String> violations = new ArrayList<>();
        final AttachmentRole role = attachment.role();

        if (role.isDerived()) {

            violations.addAll(derivedViolations(attachment, attachments));
        } else {

            unexpectedDerivation(attachment).ifPresent(violations::add);
        }
        unboundedRead(attachment, attachments).ifPresent(violations::add);
        violations.addAll(ImageRenditionRules.violationsOf(attachment, attachments));

        return violations;
    }

    private static
        List<String> derivedViolations(final StoreFileConfig attachment, final StoreFileConfigs attachments) {

        final List<String> violations = new ArrayList<>();
        final AttachmentRole role = attachment.role();

        if (role.derivation().isEmpty() && !role.isImageRenditions()) {

            violations.add(about(attachment)
                + DERIVED_FROM
                + role.derivedFrom()
                + "\" but names no derivation. Name the FileDerivation bean that computes its files with "
                + "derivation = ….class, or render resized copies of an image with "
                + "image = @ImageRenditions(sizes = {…}).");
        }
        sourceViolation(attachment, attachments).ifPresent(violations::add);

        if (!attachment.contentTypes().isEmpty()
            || !attachment.maxSize().isEmpty()
            || role.single()
            || role.isInspected()
            || role.deduplicates()) {

            violations.add(about(attachment)
                + "is derived, so nothing uploads to it: contentTypes, maxSize, "
                + "single, inspectors and dedupe describe uploads and do not apply. Declare them on \""
                + role.derivedFrom()
                + "\" instead.");
        }

        return violations;
    }

    private static
        Optional<String> sourceViolation(final StoreFileConfig attachment, final StoreFileConfigs attachments) {

        final String source = attachment.role().derivedFrom();
        final Optional<StoreFileConfig> declared = attachments.named(source);

        if (declared.isEmpty() || !declared.get().isUploadable()) {

            return Optional.of(about(attachment)
                + DERIVED_FROM
                + source
                + "\", which is not an uploaded attachment of this entity. Derive it from another @StoreFile "
                + "declared on the same entity that clients upload to.");
        }

        if (!declared.get().role().single()) {

            return Optional.of(about(attachment)
                + DERIVED_FROM
                + source
                + "\", which holds any number of files. Each upload's derived files replace the previous ones, "
                + "so the source must hold one file: declare it with single = true.");
        }

        return Optional.empty();
    }

    private static Optional<String> unexpectedDerivation(final StoreFileConfig attachment) {

        if (attachment.role().derivation().isEmpty()) {

            return Optional.empty();
        }

        return Optional.of(about(attachment)
            + "names a derivation but is not derived from anything, so the "
            + "derivation would never run. Add derivedFrom = \"<source attachment>\", or remove the derivation.");
    }

    private static
        Optional<String> unboundedRead(final StoreFileConfig attachment, final StoreFileConfigs attachments) {

        if (!attachments.isReadWhole(attachment) || !attachment.maxSize().isEmpty()) {

            return Optional.empty();
        }

        return Optional.of(about(attachment)
            + "is read whole — by its inspectors, or to derive other attachments "
            + "from it on upload or in the background — so it must declare how large an upload may be. Add maxSize, "
            + "for example maxSize = \"10MB\".");
    }

    private static String about(final StoreFileConfig attachment) {

        return PREFIX + attachment.name() + NAMED;
    }
}

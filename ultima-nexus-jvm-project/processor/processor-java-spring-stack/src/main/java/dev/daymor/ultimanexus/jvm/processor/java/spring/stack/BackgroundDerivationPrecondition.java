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

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.annotation.Derive;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.SourceStoreFileConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.OwnerIdKeys;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Validates the attachments an entity derives in the background.
 *
 * <p>
 * Each rule stops a declaration that would generate something that compiles and misbehaves, or does not compile
 * for a reason the author cannot see from the annotation:
 * </p>
 * <ul>
 * <li>{@code derive = Derive.IN_BACKGROUND} belongs to a derived attachment: on an uploaded one there is nothing
 * to derive, and the declaration would be silently ignored.</li>
 * <li>The job contract is on the compile classpath: the upload enqueues a job and a generated handler runs it,
 * both written against the framework's job queue. It is detected the way the processor detects every optional
 * framework module, by resolving one of its types.</li>
 * <li>The owner's id type reads back from text: the job's key is the owner's id as text, and the handler parses
 * it back — which only {@code UUID}, {@code Long}, {@code Integer} and {@code String} do unambiguously.</li>
 * </ul>
 *
 * <p>
 * The source's own shape — another uploaded attachment of the entity, holding one file — is checked for every
 * derived attachment by {@link AttachmentShapePrecondition}, since the current upload it keeps is what lets a
 * background derivation tell whether its upload is still worth deriving.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = BackgroundDerivationPrecondition.check(metadata, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    AttachmentShapePrecondition
 * @since  0.9.0
 */
public final class BackgroundDerivationPrecondition {

    /** A type of the job contract, resolved to tell whether the contract is on the compile classpath. */
    static final String JOB_CONTRACT_TYPE = "dev.daymor.ultimanexus.jvm.application.contract.job.JobQueuePort";

    /** Opens every diagnostic, naming the attachment it is about. */
    private static final String PREFIX = "@StoreFile(name = \"";

    /** Closes the attachment name in a diagnostic. */
    private static final String NAMED = "\") ";

    /** Introduces why the declaration needs something it does not have. */
    private static final String DERIVES_IN_BACKGROUND = "derives its files in the background, ";

    private BackgroundDerivationPrecondition() {

        // Not instantiable
    }

    /**
     * Verifies every attachment the type derives in the background, reporting each violation.
     *
     * @param  metadata    the resolved entity metadata, supplying the owner's id type.
     * @param  type        the source entity declaration, for diagnostics.
     * @param  environment the environment diagnostics are reported through and types resolved in.
     * @return             {@code true} when every background derivation is well formed.
     */
    public static
        boolean check(final EntityMetadata metadata, final SourceType type, final SourceEnvironment environment) {

        return check(metadata.boxedIdType(), type, environment);
    }

    /**
     * Verifies every attachment the type derives in the background, against an owner id type.
     *
     * @param  ownerIdType the owning entity's boxed id type.
     * @param  type        the source entity declaration, for diagnostics.
     * @param  environment the environment diagnostics are reported through and types resolved in.
     * @return             {@code true} when every background derivation is well formed.
     */
    static boolean check(final TypeName ownerIdType, final SourceType type, final SourceEnvironment environment) {

        final List<String> violations = new ArrayList<>();

        for (final StoreFileConfig attachment: SourceStoreFileConfigReader.readAll(type)) {

            violations.addAll(violationsOf(attachment, ownerIdType, environment));
        }

        for (final String violation: violations) {

            environment.error(violation, type);
        }

        return violations.isEmpty();
    }

    private static List<String> violationsOf(
        final StoreFileConfig attachment, final TypeName ownerIdType, final SourceEnvironment environment) {

        if (attachment.role().derive() != Derive.IN_BACKGROUND) {

            return List.of();
        }

        if (!attachment.role().isDerived()) {

            return List.of(about(attachment)
                + "declares derive = Derive.IN_BACKGROUND but is not derived from anything, so there is nothing to "
                + "derive. Add derivedFrom = \"<source attachment>\", or remove derive.");
        }
        final List<String> violations = new ArrayList<>();

        if (environment.findType(JOB_CONTRACT_TYPE).isEmpty()) {

            violations.add(about(attachment)
                + DERIVES_IN_BACKGROUND
                + "which runs on the framework's job queue, but the job contract is not on the compile classpath. "
                + "Add the dev.daymor.ultimanexus.jvm:application-contract-job dependency, or remove "
                + "derive = Derive.IN_BACKGROUND to derive the files on upload.");
        }

        if (!OwnerIdKeys.isSupported(ownerIdType)) {

            violations.add(about(attachment)
                + DERIVES_IN_BACKGROUND
                + "and the job scheduled for it carries the owner's id as text, which the id type "
                + ownerIdType
                + " cannot be read back from. Background derivation supports UUID, Long, Integer and String ids; "
                + "remove derive = Derive.IN_BACKGROUND to derive the files on upload.");
        }

        return violations;
    }

    private static String about(final StoreFileConfig attachment) {

        return PREFIX + attachment.name() + NAMED;
    }
}

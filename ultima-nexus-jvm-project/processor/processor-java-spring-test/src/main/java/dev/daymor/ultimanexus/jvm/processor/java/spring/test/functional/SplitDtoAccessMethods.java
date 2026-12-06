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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

/**
 * Emits the {@code FTSplitDtoTest} template-method overrides on a
 * generated {@code {Entity}FT} whose request and response wire shapes
 * are physically distinct (a SPLIT / SINGLE DTO topology) and which
 * declares a server-owned read-only field.
 *
 * <p>
 * The suite asserts the two contracts that distinguish a split wire
 * shape from a SAME one: a request carrying the read-only field is
 * rejected, and a successful create echoes the field back on the
 * response. The overrides name the read-only field, its response JSON
 * path, and a request body built by splicing the read-only field into
 * the standard valid input body.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SplitDtoAccessMethods {

    /**
     * A neutral value the server-owned-field-rejection body carries — its type is irrelevant since the field is unknown
     * to the request shape.
     */
    private static final String REJECTED_VALUE = "server-owned";

    /** Length of an empty JSON object literal ({@code "{}"}), below which there is no field to splice after. */
    private static final int EMPTY_OBJECT_LENGTH = 2;

    private SplitDtoAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the SPLIT-DTO suite should be mixed in: the entity
     * exposes a save surface and declares a server-owned read-only field
     * on a non-SAME topology.
     *
     * @param  flags the resolved surface flags
     * @param  plan  the resolved SPLIT-DTO plan, or {@code null}
     * @return       {@code true} when the suite applies
     */
    static boolean applies(final ControllerSurfaceFlags flags, @Nullable final SplitDtoPlan plan) {

        return flags.writes().hasSave() && plan != null;
    }

    /**
     * Adds the SPLIT-DTO override hooks to the builder when the suite
     * applies; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param plan        the resolved SPLIT-DTO plan, or {@code null}
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        @Nullable final SplitDtoPlan plan) {

        if (!applies(flags, plan)) {

            return;
        }
        typeBuilder
            .addMethod(FtOverrideMethods.stringReturn("getServerOwnedFieldResponsePath", plan.responseJsonPath()))
            .addMethod(FtOverrideMethods.stringReturn("getServerOwnedFieldRejectionBody",
                rejectionBody(metadata, plan.readOnlyField())));
    }

    private static String rejectionBody(final EntityMetadata metadata, final String readOnlyField) {

        final String validBody = FtRequestBodyEmitter.bodyObject(metadata, false);
        final String injected = '"' + readOnlyField + "\":\"" + REJECTED_VALUE + '"';

        if (validBody.length() <= EMPTY_OBJECT_LENGTH) {

            return "{" + injected + "}";
        }
        return validBody.substring(0, validBody.length() - 1) + ',' + injected + '}';
    }
}

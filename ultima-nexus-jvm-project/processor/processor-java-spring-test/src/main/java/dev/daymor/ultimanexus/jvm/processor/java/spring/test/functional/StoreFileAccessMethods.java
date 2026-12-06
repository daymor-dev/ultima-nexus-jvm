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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.AttachmentSamples;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

/**
 * Emits the attachment accessors the generated functional suite overrides.
 *
 * <p>
 * The attachment mixin requests {@code …/{id}/files} by default, which is where a single unnamed
 * attachment lives. An entity declaring a named one serves it elsewhere, so without this override
 * every request in the suite goes to a path that does not exist and the whole suite fails on
 * {@code 404} — not on anything it was written to check, which makes the real cause hard to see.
 * </p>
 *
 * {@snippet :
 *
 * StoreFileAccessMethods.addAll(typeBuilder, metadata, flags, storeFile);
 * }
 *
 * @author Malcolm Rozé
 * @see    FtMixinGates
 * @since  0.9.0
 */
final class StoreFileAccessMethods {

    /** JavaPoet statement returning a string literal. */
    private static final String RETURN_LITERAL = "return $S";

    private StoreFileAccessMethods() {

        // Not instantiable
    }

    /**
     * Adds the attachment accessors, when the attachment mixin applies and the attachment is named.
     *
     * @param typeBuilder the generated suite being built.
     * @param metadata    the entity metadata.
     * @param flags       the controller surface flags.
     * @param storeFile   the attachment the suite exercises.
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final StoreFileConfig storeFile) {

        if (!FtMixinGates.storeFileApplies(metadata, flags, storeFile.enabled())) {

            return;
        }

        if (!storeFile.isDefaultName()) {

            typeBuilder.addMethod(stringGetter("getAttachmentSegment", storeFile.name()));
        }

        if (!storeFile.contentTypes().isEmpty()) {

            final String accepted = AttachmentSamples.contentTypeFor(storeFile.contentTypes().getFirst());
            typeBuilder.addMethod(stringGetter("getAttachmentContentType", accepted));
            typeBuilder.addMethod(stringGetter("getAttachmentFilename", AttachmentSamples.filenameFor(accepted)));
        }
    }

    private static MethodSpec stringGetter(final String name, final String value) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_LITERAL, value)
            .build();
    }
}

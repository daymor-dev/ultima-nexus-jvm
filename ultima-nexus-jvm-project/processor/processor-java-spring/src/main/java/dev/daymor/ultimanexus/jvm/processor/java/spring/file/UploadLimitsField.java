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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;

/**
 * Emits the constant a generated upload endpoint and a generated attachment
 * service check their limits against.
 *
 * <p>
 * Resolved into a literal byte count and a literal type list while generating,
 * so the endpoint carries no parser and a malformed declaration fails the build
 * rather than the first upload.
 * </p>
 *
 * {@snippet :
 *
 * FieldSpec limits = UploadLimitsField.of(limitsType, List.of("audio/mpeg"), 1024L);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class UploadLimitsField {

    /** The generated constant's name. */
    public static final String NAME = "UPLOAD_LIMITS";

    private UploadLimitsField() {

        // Not instantiable
    }

    /**
     * Emits the limits constant.
     *
     * @param  limitsType   the neutral limits type the constant holds.
     * @param  contentTypes the accepted content types; empty accepts any.
     * @param  maximumBytes the upload ceiling in bytes; {@code 0} is unbounded.
     * @return              the constant field.
     */
    public static FieldSpec of(final ClassName limitsType, final List<String> contentTypes, final long maximumBytes) {

        return FieldSpec.builder(limitsType, NAME, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
            .initializer("$T.of($T.of($L), $LL)", limitsType, List.class, typeList(contentTypes), maximumBytes)
            .build();
    }

    private static CodeBlock typeList(final List<String> contentTypes) {

        final CodeBlock.Builder types = CodeBlock.builder();
        boolean first = true;

        for (final String contentType: contentTypes) {

            if (!first) {

                types.add(", ");
            }
            types.add("$S", contentType);
            first = false;
        }
        return types.build();
    }
}

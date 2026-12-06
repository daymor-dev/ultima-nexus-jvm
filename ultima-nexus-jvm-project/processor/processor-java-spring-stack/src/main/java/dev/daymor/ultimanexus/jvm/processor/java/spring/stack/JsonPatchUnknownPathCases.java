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

import com.squareup.javapoet.MethodSpec;

import dev.daymor.ultimanexus.jvm.annotation.PointerCheck;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Code-emission helpers for the JSON Patch walker's
 * {@code default} switch arm — the {@code PointerCheck.STRICT}
 * vs {@code LENIENT} divergence is concentrated here so the parent
 * {@link JsonPatchWalkerEmitter} stays under PMD's God-Class
 * threshold.
 *
 * <p>
 * The set / remove walkers and the read walker emit slightly
 * different default arms — the read walker yields {@code null}
 * under LENIENT (since it is inside a {@code return switch}
 * expression), while the set / remove walkers emit a no-op block.
 * Both throw the same {@code InvalidPatchOperationException} under
 * STRICT.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    JsonPatchWalkerEmitter
 * @since  0.9.0
 */
final class JsonPatchUnknownPathCases {

    /** Code template for the STRICT-mode unknown-path default arm shared by every walker. */
    private static final String STRICT_DEFAULT_TEMPLATE = "default -> throw new $T($S + $N[$N] + $S);\n";

    /** Prefix of the unknown-path error message under {@link PointerCheck#STRICT}. */
    private static final String UNKNOWN_FIELD_PREFIX = "JSON Patch references unknown field '";

    /** Suffix of the unknown-path error message under {@link PointerCheck#STRICT}. */
    private static final String UNKNOWN_FIELD_OWNER_SUFFIX = "' on ";

    private JsonPatchUnknownPathCases() {

        // Not instantiable
    }

    /**
     * Emits the default arm of a set or remove walker. STRICT
     * throws; LENIENT emits a no-op block with a comment for
     * traceability.
     *
     * @param method          the surrounding switch's
     *                        {@link MethodSpec.Builder}.
     * @param segmentsParam   the local variable name carrying the
     *                        segments array.
     * @param indexParam      the local variable name carrying the
     *                        current segment index.
     * @param ownerSimpleName the owning entity / embeddable simple
     *                        name (for message context).
     * @param check           the configured {@link PointerCheck}.
     */
    static void appendSetOrRemoveDefault(
        final MethodSpec.Builder method, final String segmentsParam, final String indexParam,
        final String ownerSimpleName, final PointerCheck check) {

        if (check == PointerCheck.STRICT) {

            method.addCode(STRICT_DEFAULT_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                UNKNOWN_FIELD_PREFIX, segmentsParam, indexParam, UNKNOWN_FIELD_OWNER_SUFFIX + ownerSimpleName);
        } else {

            method.addCode("default -> {\n    // PointerCheck.LENIENT — silently ignore unknown path on "
                + ownerSimpleName
                + "\n}\n");
        }
    }

    /**
     * Emits the default arm of a read walker. STRICT throws;
     * LENIENT yields {@code null} so the surrounding
     * {@code return switch} stays well-formed.
     *
     * @param method          the surrounding switch's
     *                        {@link MethodSpec.Builder}.
     * @param segmentsParam   the local variable name carrying the
     *                        segments array.
     * @param indexParam      the local variable name carrying the
     *                        current segment index.
     * @param ownerSimpleName the owning entity / embeddable simple
     *                        name (for message context).
     * @param check           the configured {@link PointerCheck}.
     */
    static void appendReadDefault(
        final MethodSpec.Builder method, final String segmentsParam, final String indexParam,
        final String ownerSimpleName, final PointerCheck check) {

        if (check == PointerCheck.STRICT) {

            method.addCode(STRICT_DEFAULT_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                UNKNOWN_FIELD_PREFIX, segmentsParam, indexParam, UNKNOWN_FIELD_OWNER_SUFFIX + ownerSimpleName);
        } else {

            method.addCode("default -> null;\n");
        }
    }

    /**
     * Emits the default arm of the test-equal walker. STRICT
     * throws; LENIENT yields {@code false} (the unknown path
     * makes the precondition not satisfied) so the surrounding
     * {@code return switch} stays well-formed.
     *
     * @param method          the surrounding switch's
     *                        {@link MethodSpec.Builder}.
     * @param segmentsParam   the local variable name carrying the
     *                        segments array.
     * @param indexParam      the local variable name carrying the
     *                        current segment index.
     * @param ownerSimpleName the owning entity / embeddable simple
     *                        name (for message context).
     * @param check           the configured {@link PointerCheck}.
     */
    static void appendTestEqualDefault(
        final MethodSpec.Builder method, final String segmentsParam, final String indexParam,
        final String ownerSimpleName, final PointerCheck check) {

        if (check == PointerCheck.STRICT) {

            method.addCode(STRICT_DEFAULT_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                UNKNOWN_FIELD_PREFIX, segmentsParam, indexParam, UNKNOWN_FIELD_OWNER_SUFFIX + ownerSimpleName);
        } else {

            method.addCode("default -> false;\n");
        }
    }
}

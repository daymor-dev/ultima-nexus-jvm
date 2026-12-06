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

import java.util.Map;
import java.util.Objects;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.annotation.RootPointerPolicy;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Code-emission helpers for the three RFC 6902 verbs whose entry-
 * method body is more involved than {@code ADD} / {@code REPLACE}
 * / {@code REMOVE} — namely {@code MOVE}, {@code COPY}, and
 * {@code TEST}.
 *
 * <p>
 * Pulled out of {@link JsonPatchWalkerEmitter} so that class stays
 * under PMD's God-Class threshold. The walker-name conventions
 * ({@link #walkerNameForSet}, {@link #walkerNameForRemove},
 * {@link #walkerNameForRead}) live here too because all three case
 * emitters dispatch to them.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    JsonPatchWalkerEmitter
 * @since  0.9.0
 */
final class JsonPatchVerbCases {

    /** Generated parameter name for the JSON Patch operation iterator variable. */
    static final String OP_PARAM = "op";

    /** Generated local variable name carrying the running entity model across operations. */
    static final String CURRENT_LOCAL = "current";

    /** Generated parameter name for the segment array decoded from {@code op.path()}. */
    static final String SEGMENTS_PARAM = "segments";

    /** Generated local variable name for the segments produced by a from-path lookup. */
    static final String FROM_SEGMENTS_NAME = "fromSegments";

    /** Generated local variable name for the read-then-moved value during MOVE / COPY. */
    static final String MOVED_VALUE_NAME = "movedValue";

    /** Code template for capturing {@code op.from()} into a local. */
    static final String CAPTURE_FROM_PATH_TEMPLATE = "final $T fromPath = $N.from()";

    /** Code template for the {@code fromPath == null} guard shared by MOVE + COPY. */
    static final String FROM_PATH_NULL_GUARD = "if (fromPath == null)";

    /** Code template for decoding {@code fromPath} into a segments array. */
    static final String DECODE_FROM_PATH_TEMPLATE = "final $T[] $N = $T.segments(fromPath)";

    /** Code template for emitting a {@code throw new InvalidPatchOperationException(message)} statement. */
    static final String THROW_TEMPLATE = "throw new $T($S)";

    /**
     * Diagnostic raised when {@code remove ""} is attempted — RFC 6902 has no defined semantic for removing the
     * resource.
     */
    private static final String REMOVE_ROOT_DIAGNOSTIC
        = "RFC 6902 'remove' at root pointer '' is not supported — use DELETE /\\{id} to delete the resource";

    /** Diagnostic raised when {@code move} / {@code copy} target the root pointer. */
    private static final String MOVE_COPY_ROOT_DIAGNOSTIC = "RFC 6902 'move' / 'copy' to root pointer '' is not"
        + " supported — use 'add' or 'replace' for whole-resource updates";

    /** Diagnostic raised when a root-pointer {@code test} fails (whole-entity equality returns false). */
    private static final String TEST_ROOT_FAILED_DIAGNOSTIC = "RFC 6902 'test' at root pointer '' failed: ";

    /** Code template for opening a {@code case Op.TEST -> ...} switch arm in the entry method. */
    private static final String CASE_TEST_OPEN = "case $T.TEST ->";

    /** Diagnostic raised when the {@code add} / {@code replace} root payload is not a JSON object. */
    private static final String ROOT_VALUE_TYPE_PREFIX = "RFC 6902 root-pointer value must be a JSON object, got ";

    /** Diagnostic raised when the {@link RootPointerPolicy#REJECT} policy is configured. */
    private static final String ROOT_REJECT_DIAGNOSTIC = "RFC 6902 root-pointer replacement is disabled by"
        + " @Patch(rootPointer = REJECT) — use PUT /\\{id} for whole-resource replacement";

    private JsonPatchVerbCases() {

        // Not instantiable
    }

    /**
     * Returns the per-owner walker method name used to set a leaf
     * value during {@code ADD} / {@code REPLACE} / {@code MOVE}
     * (destination side) / {@code COPY} (destination side).
     *
     * @param  ownerSimpleName the owning entity / embeddable simple
     *                         name.
     * @return                 the walker method name.
     */
    static String walkerNameForSet(final String ownerSimpleName) {

        return "set" + ownerSimpleName + "At";
    }

    /**
     * Returns the per-owner walker method name used to clear a leaf
     * value during {@code REMOVE} / {@code MOVE} (source side).
     *
     * @param  ownerSimpleName the owning entity / embeddable simple
     *                         name.
     * @return                 the walker method name.
     */
    static String walkerNameForRemove(final String ownerSimpleName) {

        return "remove" + ownerSimpleName + "At";
    }

    /**
     * Returns the per-owner walker method name used to read a leaf
     * value during {@code TEST} / {@code MOVE} / {@code COPY}
     * (source side).
     *
     * @param  ownerSimpleName the owning entity / embeddable simple
     *                         name.
     * @return                 the walker method name.
     */
    static String walkerNameForRead(final String ownerSimpleName) {

        return "read" + ownerSimpleName + "At";
    }

    /**
     * Emits the {@code if (segments.length == 0) \{ ... \}}
     * pre-dispatch arm that handles RFC 6902 operations addressing
     * the root JSON Pointer ({@code ""}).
     *
     * <p>
     * Behaviour depends on {@code policy}: under
     * {@link RootPointerPolicy#MERGE}, {@code add} and
     * {@code replace} reuse the per-entity {@code applyMergePatch}
     * helper to deep-merge the wire object into the running entity;
     * {@code remove} / {@code move} / {@code copy} / {@code test} are
     * rejected with their respective diagnostics. Under
     * {@link RootPointerPolicy#REJECT}, every root-pointer operation
     * is rejected with a {@code "use PUT /\{id}"} diagnostic.
     * </p>
     *
     * <p>
     * Emits a trailing {@code continue;} so the surrounding
     * {@code for} loop skips the per-segment verb dispatch when the
     * pointer is the root.
     * </p>
     *
     * @param method     the entry-method's
     *                   {@link MethodSpec.Builder}.
     * @param policy     the resolved
     *                   {@link RootPointerPolicy} from
     *                   {@code @Patch(rootPointer = ...)}.
     * @param entityType the top-level entity type used to resolve
     *                   the per-entity whole-object equality
     *                   helper for root-pointer
     *                   {@code test ""} dispatch.
     */
    static void appendRootPointerDispatch(
        final MethodSpec.Builder method, final RootPointerPolicy policy, final ClassName entityType) {

        method.beginControlFlow("if ($N.length == 0)", SEGMENTS_PARAM);
        method.beginControlFlow("switch ($N.op())", OP_PARAM);

        if (policy == RootPointerPolicy.REJECT) {

            method.addCode("case $T.ADD, $T.REPLACE -> throw new $T($S);\n", SpringClassNames.JSON_PATCH_OP,
                SpringClassNames.JSON_PATCH_OP, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                ROOT_REJECT_DIAGNOSTIC);
        } else {

            appendRootPointerMergeArm(method);
        }
        method.addCode("case $T.REMOVE -> throw new $T($S);\n", SpringClassNames.JSON_PATCH_OP,
            SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION, REMOVE_ROOT_DIAGNOSTIC);
        method.addCode("case $T.MOVE, $T.COPY -> throw new $T($S);\n", SpringClassNames.JSON_PATCH_OP,
            SpringClassNames.JSON_PATCH_OP, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
            MOVE_COPY_ROOT_DIAGNOSTIC);
        appendRootPointerTestArm(method, entityType);
        method.endControlFlow();
        method.addStatement("continue");
        method.endControlFlow();
    }

    private static void appendRootPointerTestArm(final MethodSpec.Builder method, final ClassName entityType) {

        final String wholeHelper = JsonPatchTestEqualityEmitter.wholeObjectHelperName(entityType.simpleName());

        method.beginControlFlow(CASE_TEST_OPEN, SpringClassNames.JSON_PATCH_OP)
            .beginControlFlow("if (!$N($N, $N.value()))", wholeHelper, CURRENT_LOCAL, OP_PARAM)
            .addStatement("throw new $T($S + $N.value())", SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                TEST_ROOT_FAILED_DIAGNOSTIC, OP_PARAM)
            .endControlFlow()
            .endControlFlow();
    }

    private static void appendRootPointerMergeArm(final MethodSpec.Builder method) {

        final ParameterizedTypeName wildcardMap = ParameterizedTypeName.get(ClassName.get(Map.class),
            WildcardTypeName.subtypeOf(Object.class), WildcardTypeName.subtypeOf(Object.class));
        final ParameterizedTypeName typedMap = ParameterizedTypeName.get(ClassName.get(Map.class),
            ClassName.get(String.class), ClassName.get(Object.class));

        method.beginControlFlow("case $T.ADD, $T.REPLACE ->", SpringClassNames.JSON_PATCH_OP,
            SpringClassNames.JSON_PATCH_OP);
        method.beginControlFlow("if (!($N.value() instanceof $T rootMap))", OP_PARAM, wildcardMap)
            .addStatement("throw new $T($S + ($N.value() == null ? $S : $N.value().getClass().getSimpleName()))",
                SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION, ROOT_VALUE_TYPE_PREFIX, OP_PARAM, "null", OP_PARAM)
            .endControlFlow();
        method.addStatement("@$T($S) final $T typedRoot = ($T) ($T) rootMap", ClassName.get(SuppressWarnings.class),
            "unchecked", typedMap, typedMap, wildcardMap);
        method.addStatement("$N = applyMergePatch($N, $T.of(typedRoot))", CURRENT_LOCAL, CURRENT_LOCAL,
            SpringClassNames.MERGE_PATCH);
        method.endControlFlow();
    }

    /**
     * Emits the {@code case Op.MOVE -> ...} arm into the given
     * entry-method builder.
     *
     * @param method     the entry-method's
     *                   {@link MethodSpec.Builder}.
     * @param entityType the top-level entity type used to resolve
     *                   the walker names.
     */
    static void appendMoveCase(final MethodSpec.Builder method, final ClassName entityType) {

        method.beginControlFlow("case $T.MOVE ->", SpringClassNames.JSON_PATCH_OP)
            .addStatement(CAPTURE_FROM_PATH_TEMPLATE, String.class, OP_PARAM)
            .beginControlFlow(FROM_PATH_NULL_GUARD)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                "RFC 6902 'move' operation requires a 'from' pointer")
            .endControlFlow()
            .addStatement(DECODE_FROM_PATH_TEMPLATE, String.class, FROM_SEGMENTS_NAME, SpringClassNames.JSON_POINTERS)
            .addStatement("final $T $N = $N($N, $N, 0)", Object.class, MOVED_VALUE_NAME,
                walkerNameForRead(entityType.simpleName()), CURRENT_LOCAL, FROM_SEGMENTS_NAME)
            .addStatement("$N = $N($N, $N, 0)", CURRENT_LOCAL, walkerNameForRemove(entityType.simpleName()),
                CURRENT_LOCAL, FROM_SEGMENTS_NAME)
            .addStatement("$N = $N($N, $N, 0, $N, true)", CURRENT_LOCAL, walkerNameForSet(entityType.simpleName()),
                CURRENT_LOCAL, SEGMENTS_PARAM, MOVED_VALUE_NAME)
            .endControlFlow();
    }

    /**
     * Emits the {@code case Op.COPY -> ...} arm into the given
     * entry-method builder.
     *
     * @param method     the entry-method's
     *                   {@link MethodSpec.Builder}.
     * @param entityType the top-level entity type used to resolve
     *                   the walker names.
     */
    static void appendCopyCase(final MethodSpec.Builder method, final ClassName entityType) {

        method.beginControlFlow("case $T.COPY ->", SpringClassNames.JSON_PATCH_OP)
            .addStatement(CAPTURE_FROM_PATH_TEMPLATE, String.class, OP_PARAM)
            .beginControlFlow(FROM_PATH_NULL_GUARD)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                "RFC 6902 'copy' operation requires a 'from' pointer")
            .endControlFlow()
            .addStatement(DECODE_FROM_PATH_TEMPLATE, String.class, FROM_SEGMENTS_NAME, SpringClassNames.JSON_POINTERS)
            .addStatement("final $T copiedValue = $N($N, $N, 0)", Object.class,
                walkerNameForRead(entityType.simpleName()), CURRENT_LOCAL, FROM_SEGMENTS_NAME)
            .addStatement("$N = $N($N, $N, 0, copiedValue, true)", CURRENT_LOCAL,
                walkerNameForSet(entityType.simpleName()), CURRENT_LOCAL, SEGMENTS_PARAM)
            .endControlFlow();
    }

    /**
     * Emits the {@code case Op.TEST -> ...} arm into the given
     * entry-method builder. Dispatches through the per-owner
     * test-equal walker emitted by
     * {@link JsonPatchTestEqualityEmitter} so that typed leaves
     * compare per RFC 6902 §4.6 (numeric equivalence,
     * case-sensitive string equality, recursive embeddable
     * equality), not via {@link Objects#equals(Object, Object)}.
     *
     * @param method     the entry-method's
     *                   {@link MethodSpec.Builder}.
     * @param entityType the top-level entity type used to resolve
     *                   the walker names.
     */
    static void appendTestCase(final MethodSpec.Builder method, final ClassName entityType) {

        method.beginControlFlow(CASE_TEST_OPEN, SpringClassNames.JSON_PATCH_OP)
            .beginControlFlow("if (!$N($N, $N, 0, $N.value()))",
                JsonPatchTestEqualityEmitter.walkerNameForTestEqualAt(entityType.simpleName()), CURRENT_LOCAL,
                SEGMENTS_PARAM, OP_PARAM)
            .addStatement("throw new $T($S + $N.path() + $S + $N.value())",
                SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION, "RFC 6902 'test' failed at path '", OP_PARAM,
                "': expected ", OP_PARAM)
            .endControlFlow()
            .endControlFlow();
    }
}

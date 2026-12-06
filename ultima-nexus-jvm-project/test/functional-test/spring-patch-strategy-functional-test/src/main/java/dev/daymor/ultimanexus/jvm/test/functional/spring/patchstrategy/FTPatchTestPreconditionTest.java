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

package dev.daymor.ultimanexus.jvm.test.functional.spring.patchstrategy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Functional test interface for the RFC 6902 JSON Patch {@code op:test}
 * precondition semantics and the architectural rejections JSON Patch
 * payloads must enforce.
 *
 * <p>
 * Each test seeds one entity, then drives a single PATCH through
 * {@code PATCH /{id}} with the JSON Patch {@code Content-Type}. The
 * precondition cases establish a known scalar value with a leading
 * {@code add}, then prove a matching {@code op:test} passes (200)
 * while a mismatching one fails the whole patch atomically (400) and
 * leaves the value unchanged — verified by reading the entity back
 * over HTTP. The rejection cases
 * prove a root-pointer {@code remove} and an unknown-path
 * {@code replace} are both rejected. The enum cases live in
 * {@link FTPatchEnumPreconditionTest}, mixed in only for an entity that
 * carries a patchable enum field. Every test here is a JSON Patch, so the
 * generator mixes this suite in only for an entity serving that strategy. The wire-body
 * builders and HTTP drivers live in {@link PreconditionPatchBodies}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @see    PreconditionPatchBodies
 * @since  0.9.0
 */
public interface FTPatchTestPreconditionTest extends FTTestBase {

    /** RFC 6902 JSON Patch media type. */
    String JSON_PATCH_TYPE = "application/json-patch+json";

    /** Known value the scalar precondition cases establish before testing against it. */
    String KNOWN_VALUE = "Known precondition value";

    /** Value the scalar mismatch case tests against — never the established value. */
    String WRONG_VALUE = "Mismatching precondition value";

    /** Value a rejected patch would write if it were not rejected first. */
    String UNREACHED_VALUE = "Should not be applied";

    /**
     * Seeds one entity and returns its id path segment.
     *
     * @return The seeded entity's id path segment.
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * Returns the RFC 6901 JSON pointer to the scalar {@code String}
     * field (for example {@code /name}).
     *
     * @return The scalar field pointer.
     */
    String getPreconditionPointer();

    /**
     * Returns the JSON path reading the scalar field on the GET
     * response (for example {@code $.name}).
     *
     * @return The scalar field JSON path.
     */
    String getPreconditionJsonPath();

    /**
     * Proves a matching {@code op:test} lets the following
     * {@code replace} apply — the precondition holds, so the whole
     * patch succeeds.
     */
    @Test
    @DisplayName("JSON Patch op:test succeeds on a scalar match and the patch applies")
    default void shouldSucceedTestPreconditionOnScalarMatchUnderJsonPatch() {

        final String idPath = createAndPersistEntityReturningIdPath();
        PreconditionPatchBodies.establishValue(this, idPath, getPreconditionPointer(), KNOWN_VALUE);

        PreconditionPatchBodies.assertScalarPatchApplied(this, idPath,
            PreconditionPatchBodies.testThenReplace(getPreconditionPointer(), KNOWN_VALUE, UNREACHED_VALUE),
            getPreconditionJsonPath(), UNREACHED_VALUE);
    }

    /**
     * Proves a mismatching {@code op:test} fails the whole patch
     * atomically — the following {@code replace} must not apply, so the
     * established value survives.
     */
    @Test
    @DisplayName("JSON Patch op:test fails the whole patch atomically on a scalar mismatch")
    default void shouldFailWholePatchAtomicallyOnScalarMismatchUnderJsonPatch() {

        final String idPath = createAndPersistEntityReturningIdPath();
        PreconditionPatchBodies.establishValue(this, idPath, getPreconditionPointer(), KNOWN_VALUE);

        PreconditionPatchBodies.assertScalarPatchRolledBack(this, idPath,
            PreconditionPatchBodies.testThenReplace(getPreconditionPointer(), WRONG_VALUE, UNREACHED_VALUE),
            getPreconditionJsonPath(), KNOWN_VALUE);
    }

    /**
     * Proves a root-pointer {@code remove} is rejected — JSON Patch
     * cannot remove the whole resource document.
     */
    @Test
    @DisplayName("JSON Patch rejects a root-pointer remove")
    default void shouldRejectRootPointerRemoveUnderJsonPatch() {

        final String idPath = createAndPersistEntityReturningIdPath();

        PreconditionPatchBodies.assertPatchRejected(this, idPath, JSON_PATCH_TYPE,
            PreconditionPatchBodies.removeRootPointer());
    }

    /**
     * Proves an unknown-path {@code replace} is rejected under the
     * strict pointer-resolution mode.
     */
    @Test
    @DisplayName("JSON Patch rejects an unknown path in strict mode")
    default void shouldRejectUnknownPathUnderJsonPatchInStrictMode() {

        final String idPath = createAndPersistEntityReturningIdPath();

        PreconditionPatchBodies.assertPatchRejected(this, idPath, JSON_PATCH_TYPE,
            PreconditionPatchBodies.replaceUnknownPath());
    }
}

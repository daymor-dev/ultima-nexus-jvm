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
 * Functional test interface for the RFC 6902 {@code op:test} precondition on
 * the enum field of a patchable entity: a test on an in-set constant passes,
 * a test on a non-existent constant fails.
 *
 * <p>
 * The generator mixes this suite in only for an entity that carries a
 * patchable enum field and serves the JSON Patch strategy, so the enum hooks
 * are abstract and no test here depends on a runtime condition.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTPatchTestPreconditionTest
 * @since  0.9.0
 */
public interface FTPatchEnumPreconditionTest extends FTTestBase {

    /**
     * Seeds one entity and returns its id path segment.
     *
     * @return The seeded entity's id path segment.
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * Returns the RFC 6901 JSON pointer to the enum field.
     *
     * @return The enum field pointer.
     */
    String getPreconditionEnumPointer();

    /**
     * Returns a valid alternate enum constant name.
     *
     * @return The alternate enum value.
     */
    String getPreconditionEnumValue();

    /**
     * Proves {@code op:test} on an in-set enum constant passes.
     */
    @Test
    @DisplayName("JSON Patch op:test succeeds on an in-set enum value")
    default void shouldSucceedTestOnEnumValueUnderJsonPatch() {

        final String idPath = createAndPersistEntityReturningIdPath();
        PreconditionPatchBodies.establishValue(this, idPath, getPreconditionEnumPointer(), getPreconditionEnumValue());

        PreconditionPatchBodies.assertPatchSucceeds(this, idPath, FTPatchTestPreconditionTest.JSON_PATCH_TYPE,
            PreconditionPatchBodies.testOnly(getPreconditionEnumPointer(), getPreconditionEnumValue()));
    }

    /**
     * Proves {@code op:test} on a non-existent enum constant fails.
     */
    @Test
    @DisplayName("JSON Patch op:test fails on a non-existent enum value")
    default void shouldFailTestOnNonExistentEnumValueUnderJsonPatch() {

        final String idPath = createAndPersistEntityReturningIdPath();

        PreconditionPatchBodies.assertPatchRejected(this, idPath, FTPatchTestPreconditionTest.JSON_PATCH_TYPE,
            PreconditionPatchBodies.testOnly(getPreconditionEnumPointer(), "DOES_NOT_EXIST"));
    }
}

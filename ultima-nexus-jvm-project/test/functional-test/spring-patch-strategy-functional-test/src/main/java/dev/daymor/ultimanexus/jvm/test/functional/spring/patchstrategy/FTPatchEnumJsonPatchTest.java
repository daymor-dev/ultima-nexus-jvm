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
 * Functional test interface for an RFC 6902 JSON Patch {@code add} on the
 * enum field of a patchable entity, with string coercion.
 *
 * <p>
 * The generator mixes this suite in only for an entity that carries a
 * patchable enum field and serves the JSON Patch strategy, so the enum hooks
 * are abstract and no test here depends on a runtime condition.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTPatchEnumJsonPatchTest extends FTTestBase {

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
    String getEnumPointer();

    /**
     * Returns the JSON path reading the enum field on the GET response.
     *
     * @return The enum field JSON path.
     */
    String getEnumJsonPath();

    /**
     * Returns a valid alternate enum constant name.
     *
     * @return The alternate enum value.
     */
    String getEnumAlternateValue();

    /**
     * Adds an enum value via JSON Patch with string coercion on a field
     * absent from the minimal seed and confirms the coerced read.
     */
    @Test
    @DisplayName("JSON Patch add on an enum field coerces the string value")
    default void shouldAddEnumFieldUnderJsonPatchWithCoercion() {

        final String idPath = createAndPersistEntityReturningIdPath();

        ScalarPatchDriver.patchExpectingOk(this, idPath, ScalarPatchDriver.JSON_PATCH_TYPE,
            ScalarPatchDriver.jsonAdd(getEnumPointer(), getEnumAlternateValue()));

        ScalarPatchDriver.assertJsonPathEquals(this, idPath, getEnumJsonPath(), getEnumAlternateValue());
    }
}

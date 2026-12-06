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

package dev.daymor.ultimanexus.jvm.application.contract.patch;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPatchOperation.Op;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link JsonPatchOperation} verifying canonical
 * constructor null-validation and per-verb factory shapes.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JsonPatchOperationTest {

    /** Common JSON Pointer used by the tests. */
    private static final String NAME_PATH = "/name";

    /** A second JSON Pointer used by move/copy tests. */
    private static final String OLD_PATH = "/oldName";

    /** JSON Pointer used by the {@code test} verb assertions. */
    private static final String VERSION_PATH = "/version";

    /** Sample {@code add} value used across the factory tests. */
    private static final String NAME_VALUE = "Acme";

    /** Sample {@code replace} value used across the factory tests. */
    private static final String REPLACEMENT_VALUE = "Acme Inc";

    /** Sample expected value for the {@code test} operation. */
    private static final int EXPECTED_VERSION = 42;

    @Nested
    class CanonicalConstructorTests {

        @Test
        void shouldRejectNullOp() {

            assertThatNullPointerException().isThrownBy(() -> new JsonPatchOperation(null, NAME_PATH, null, null))
                .withMessage("op");
        }

        @Test
        void shouldRejectNullPath() {

            assertThatNullPointerException().isThrownBy(() -> new JsonPatchOperation(Op.REMOVE, null, null, null))
                .withMessage("path");
        }

        @Test
        void shouldAcceptNullFromAndValue() {

            final JsonPatchOperation operation = new JsonPatchOperation(Op.REMOVE, NAME_PATH, null, null);

            assertThat(operation.from()).isNull();
            assertThat(operation.value()).isNull();
        }
    }

    @Nested
    class FactoryTests {

        @Test
        void shouldBuildAddOperation() {

            final JsonPatchOperation op = JsonPatchOperation.add(NAME_PATH, NAME_VALUE);

            assertThat(op).isEqualTo(new JsonPatchOperation(Op.ADD, NAME_PATH, null, NAME_VALUE));
        }

        @Test
        void shouldBuildRemoveOperation() {

            final JsonPatchOperation op = JsonPatchOperation.remove(NAME_PATH);

            assertThat(op).isEqualTo(new JsonPatchOperation(Op.REMOVE, NAME_PATH, null, null));
        }

        @Test
        void shouldBuildReplaceOperation() {

            final JsonPatchOperation op = JsonPatchOperation.replace(NAME_PATH, REPLACEMENT_VALUE);

            assertThat(op).isEqualTo(new JsonPatchOperation(Op.REPLACE, NAME_PATH, null, REPLACEMENT_VALUE));
        }

        @Test
        void shouldBuildMoveOperationWithFromAndPath() {

            final JsonPatchOperation op = JsonPatchOperation.move(OLD_PATH, NAME_PATH);

            assertThat(op).isEqualTo(new JsonPatchOperation(Op.MOVE, NAME_PATH, OLD_PATH, null));
        }

        @Test
        void shouldBuildCopyOperationWithFromAndPath() {

            final JsonPatchOperation op = JsonPatchOperation.copy(OLD_PATH, NAME_PATH);

            assertThat(op).isEqualTo(new JsonPatchOperation(Op.COPY, NAME_PATH, OLD_PATH, null));
        }

        @Test
        void shouldBuildTestOperationWithExpectedValue() {

            final JsonPatchOperation op = JsonPatchOperation.test(VERSION_PATH, EXPECTED_VERSION);

            assertThat(op).isEqualTo(new JsonPatchOperation(Op.TEST, VERSION_PATH, null, EXPECTED_VERSION));
        }
    }

    @Nested
    class OpEnumTests {

        @Test
        void shouldContainAllExpectedVerbsInOrder() {

            assertThat(Op.values()).containsExactly(Op.ADD, Op.REMOVE, Op.REPLACE, Op.MOVE, Op.COPY, Op.TEST);
        }
    }
}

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

package dev.daymor.ultimanexus.jvm.annotation;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CrudOperation} verifying enum constants
 * and value completeness.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CrudOperationTest {

    @Nested
    class EnumConstantTests {

        @Test
        void shouldContainAllExpectedOperationsInOrder() {

            assertThat(CrudOperation.values()).containsExactly(CrudOperation.SAVE, CrudOperation.SAVE_INTERNAL,
                CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.COUNT, CrudOperation.AGGREGATE,
                CrudOperation.EXISTS_BY_ID, CrudOperation.UPDATE_BY_ID, CrudOperation.PATCH_BY_ID,
                CrudOperation.DELETE_BY_ID);
        }

        @Test
        void shouldResolveFromNameWhenAggregate() {

            assertThat(CrudOperation.valueOf("AGGREGATE")).isEqualTo(CrudOperation.AGGREGATE);
        }

        @Test
        void shouldResolveFromNameWhenSave() {

            assertThat(CrudOperation.valueOf("SAVE")).isEqualTo(CrudOperation.SAVE);
        }

        @Test
        void shouldResolveFromNameWhenSaveInternal() {

            assertThat(CrudOperation.valueOf("SAVE_INTERNAL")).isEqualTo(CrudOperation.SAVE_INTERNAL);
        }

        @Test
        void shouldResolveFromNameWhenFindById() {

            assertThat(CrudOperation.valueOf("FIND_BY_ID")).isEqualTo(CrudOperation.FIND_BY_ID);
        }

        @Test
        void shouldResolveFromNameWhenFindAll() {

            assertThat(CrudOperation.valueOf("FIND_ALL")).isEqualTo(CrudOperation.FIND_ALL);
        }

        @Test
        void shouldResolveFromNameWhenCount() {

            assertThat(CrudOperation.valueOf("COUNT")).isEqualTo(CrudOperation.COUNT);
        }

        @Test
        void shouldResolveFromNameWhenExistsById() {

            assertThat(CrudOperation.valueOf("EXISTS_BY_ID")).isEqualTo(CrudOperation.EXISTS_BY_ID);
        }

        @Test
        void shouldResolveFromNameWhenUpdateById() {

            assertThat(CrudOperation.valueOf("UPDATE_BY_ID")).isEqualTo(CrudOperation.UPDATE_BY_ID);
        }

        @Test
        void shouldResolveFromNameWhenPatchById() {

            assertThat(CrudOperation.valueOf("PATCH_BY_ID")).isEqualTo(CrudOperation.PATCH_BY_ID);
        }

        @Test
        void shouldResolveFromNameWhenDeleteById() {

            assertThat(CrudOperation.valueOf("DELETE_BY_ID")).isEqualTo(CrudOperation.DELETE_BY_ID);
        }
    }
}

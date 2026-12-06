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
 * Unit tests for {@link HttpCachePolicy} verifying the enum
 * constants and value completeness.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HttpCachePolicyTest {

    @Nested
    class EnumConstantTests {

        @Test
        void shouldContainAllExpectedPoliciesInOrder() {

            assertThat(HttpCachePolicy.values()).containsExactly(HttpCachePolicy.AUTO, HttpCachePolicy.PUBLIC,
                HttpCachePolicy.PRIVATE, HttpCachePolicy.NO_STORE);
        }

        @Test
        void shouldResolveFromNameWhenAuto() {

            assertThat(HttpCachePolicy.valueOf("AUTO")).isEqualTo(HttpCachePolicy.AUTO);
        }

        @Test
        void shouldResolveFromNameWhenPublic() {

            assertThat(HttpCachePolicy.valueOf("PUBLIC")).isEqualTo(HttpCachePolicy.PUBLIC);
        }

        @Test
        void shouldResolveFromNameWhenPrivate() {

            assertThat(HttpCachePolicy.valueOf("PRIVATE")).isEqualTo(HttpCachePolicy.PRIVATE);
        }

        @Test
        void shouldResolveFromNameWhenNoStore() {

            assertThat(HttpCachePolicy.valueOf("NO_STORE")).isEqualTo(HttpCachePolicy.NO_STORE);
        }
    }
}

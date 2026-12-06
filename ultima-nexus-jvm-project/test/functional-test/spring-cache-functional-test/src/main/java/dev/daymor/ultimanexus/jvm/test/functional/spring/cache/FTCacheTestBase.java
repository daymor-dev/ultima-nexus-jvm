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

package dev.daymor.ultimanexus.jvm.test.functional.spring.cache;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Parent base for cache-related functional test interfaces.
 *
 * <p>
 * Extends {@link FTTestBase} with template methods specific to
 * resources where the framework emits HTTP {@code Cache-Control}
 * headers (entities decorated with {@code @Cached}). Concrete test
 * classes supply the path so the same set of default tests can run
 * against any application.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class CompanyCacheFT implements FTCacheControlHeaderTest {
 *
 *     @Override
 *     public String getCachedEntityPath() {
 *
 *         return "/tags";
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTCacheTestBase extends FTTestBase {

    /**
     * Returns the base path of a resource whose entity is
     * decorated with {@code @Cached} (e.g. {@code "/tags"}).
     *
     * @return The cached resource's base path.
     */
    String getCachedEntityPath();
}

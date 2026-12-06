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

package dev.daymor.ultimanexus.jvm.test.functional.spring.writable;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Base interface for writable functional tests.
 *
 * <p>
 * Extends {@link FTTestBase} with template methods specific to
 * write operations, such as providing valid JSON request bodies.
 * When a concrete test class implements multiple writable FT
 * interfaces, these methods only need to be implemented once.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTSaveTest, FTUpdateByIdTest {
 *
 *     @Override
 *     public String getValidInputJson() {
 *
 *         return "{\"name\":\"Acme\"}";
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
public interface FTWritableTestBase extends FTTestBase {

    /**
     * Returns a valid JSON request body for write endpoints.
     *
     * @return A JSON string representing a valid input.
     */
    String getValidInputJson();
}

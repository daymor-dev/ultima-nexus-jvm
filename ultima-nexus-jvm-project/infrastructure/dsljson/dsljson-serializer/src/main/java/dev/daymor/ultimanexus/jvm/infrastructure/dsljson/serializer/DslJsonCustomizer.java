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

package dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer;

import com.dslplatform.json.DslJson;

/**
 * Callback interface for customising the {@link DslJson} instance
 * used by the DSL-JSON serializer infrastructure.
 *
 * <p>
 * Implement this interface and register it as a Spring component
 * to add custom converters, writers, or readers to the shared
 * {@link DslJson} instance before it is used for serialization.
 * </p>
 *
 * {@snippet :
 * @Component
 * public class CustomDslJsonCustomizer implements DslJsonCustomizer {
 *
 *     @Override
 *     public void customize(DslJson<Object> dslJson) {
 *
 *         dslJson.registerWriter(UUID.class, new UuidConverter());
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@FunctionalInterface
public interface DslJsonCustomizer {

    /**
     * Customize the given DslJson instance.
     *
     * @param dslJson the DslJson instance to customize
     */
    void customize(DslJson<Object> dslJson);
}

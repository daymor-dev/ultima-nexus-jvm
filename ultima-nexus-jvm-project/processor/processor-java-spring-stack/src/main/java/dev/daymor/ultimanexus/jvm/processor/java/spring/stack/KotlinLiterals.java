/*
 * Copyright (C) 2026 daymor.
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

import java.util.List;
import java.util.stream.Collectors;

/**
 * Renders values as Kotlin source for the generated multiplatform screens.
 *
 * {@snippet :
 *
 * String types = KotlinLiterals.strings(List.of("image/png", "image/jpeg")); // "image/png", "image/jpeg"
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class KotlinLiterals {

    private KotlinLiterals() {

        // Not instantiable
    }

    /**
     * Renders strings as comma-separated Kotlin string literals, ready to sit
     * inside a {@code listOf(...)} or {@code setOf(...)}.
     *
     * @param  values the values, which contain no quote or backslash.
     * @return        the literals, or empty when there are none.
     */
    static String strings(final List<String> values) {

        return values.stream().map(value -> '"' + value + '"').collect(Collectors.joining(", "));
    }
}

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

package dev.daymor.ultimanexus.jvm.processor.source;

import java.util.List;
import java.util.Optional;

/**
 * A {@link SourceAnnotation} that declares no member values, so a test fake
 * implements only the name, the members and the meta-annotations it exercises.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
interface StubAnnotation extends SourceAnnotation {

    @Override
    default boolean hasAttribute(final String attribute) {

        return false;
    }

    @Override
    default Optional<Boolean> booleanValue(final String attribute) {

        return Optional.empty();
    }

    @Override
    default Optional<Integer> intValue(final String attribute) {

        return Optional.empty();
    }

    @Override
    default Optional<Long> longValue(final String attribute) {

        return Optional.empty();
    }

    @Override
    default Optional<String> enumValue(final String attribute) {

        return Optional.empty();
    }

    @Override
    default List<String> stringArrayValue(final String attribute) {

        return List.of();
    }

    @Override
    default List<String> enumArrayValue(final String attribute) {

        return List.of();
    }

    @Override
    default List<Integer> intArrayValue(final String attribute) {

        return List.of();
    }

    @Override
    default Optional<String> classValue(final String attribute) {

        return Optional.empty();
    }

    @Override
    default List<String> classArrayValue(final String attribute) {

        return List.of();
    }

    @Override
    default Optional<SourceAnnotation> annotationValue(final String attribute) {

        return Optional.empty();
    }

    @Override
    default List<SourceAnnotation> annotationArrayValue(final String attribute) {

        return List.of();
    }
}

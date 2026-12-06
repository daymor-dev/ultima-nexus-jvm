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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the result of storing a parent with its children.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CreatedWithChildrenTest {

    /** The parent. */
    private static final String PARENT = "parent";

    /** The first child. */
    private static final String FIRST = "first";

    /** The second child. */
    private static final String SECOND = "second";

    /** The third child. */
    private static final String THIRD = "third";

    @Test
    void shouldKeepChildrenInOrderWhenCreated() {

        // Arrange
        final List<String> children = List.of(FIRST, SECOND, THIRD);

        // Act
        final CreatedWithChildren<String, String> created = new CreatedWithChildren<>(PARENT, children);

        // Assert
        assertThat(created.parent()).isEqualTo(PARENT);
        assertThat(created.children()).containsExactly(FIRST, SECOND, THIRD);
    }

    @Test
    void shouldNotFollowLaterChangesWhenChildrenListIsMutated() {

        // Arrange
        final List<String> children = new ArrayList<>(List.of(FIRST));
        final CreatedWithChildren<String, String> created = new CreatedWithChildren<>(PARENT, children);

        // Act
        children.add(SECOND);

        // Assert
        assertThat(created.children()).containsExactly(FIRST);
        assertThatThrownBy(() -> created.children().add(THIRD)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldRefuseWhenParentIsMissing() {

        // Arrange
        final List<String> children = List.of();

        // Act & Assert
        assertThatThrownBy(() -> new CreatedWithChildren<>(null, children)).isInstanceOf(NullPointerException.class);
    }
}

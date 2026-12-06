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

package dev.daymor.ultimanexus.jvm.application.contract.event;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntityTypeNames}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityTypeNamesTest {

    /** The declared name every fixture below stands for. */
    private static final String DECLARED = "Order";

    @Test
    void shouldKeepTheNameWhenTheClassIsTheDeclaredType() {

        assertThat(EntityTypeNames.declaredNameOf(Order.class)).isEqualTo(DECLARED);
    }

    @Test
    void shouldStripTheSuffixWhenTheClassIsTheGeneratedEntity() {

        assertThat(EntityTypeNames.declaredNameOf(OrderEntity.class)).isEqualTo(DECLARED);
    }

    @Test
    void shouldStripTheSuffixWhenTheClassIsTheGeneratedModel() {

        assertThat(EntityTypeNames.declaredNameOf(OrderModel.class)).isEqualTo(DECLARED);
    }

    @Test
    void shouldKeepTheNameWhenItIsOnlyTheSuffix() {

        // Stripping would leave an empty name, which names nothing a reader could ask for.
        assertThat(EntityTypeNames.declaredNameOf(Entity.class)).isEqualTo("Entity");
    }

    /**
     * A declared source type.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private record Order() {

        // Only the class name matters here.
    }

    /**
     * The persistence entity generated for {@link Order}.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private record OrderEntity() {

        // Only the class name matters here.
    }

    /**
     * The domain model generated for {@link Order}.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private record OrderModel() {

        // Only the class name matters here.
    }

    /**
     * A class whose whole name is a generated suffix.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private record Entity() {

        // Only the class name matters here.
    }
}

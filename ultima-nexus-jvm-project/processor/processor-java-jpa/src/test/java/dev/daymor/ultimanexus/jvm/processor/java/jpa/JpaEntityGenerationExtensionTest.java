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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JpaEntityGenerationExtension#suppressesAutoDetection(SourceAnnotation)}
 * verifying the dual gate: a mapping annotation suppresses
 * auto-detection only when BOTH its FQN starts with
 * {@code jakarta.persistence.} AND its simple name is in the
 * recognised mapping-annotation set.
 *
 * <p>
 * Regresses if the FQN-prefix gate is ever removed: a user-defined
 * {@code com.example.Column} would silently suppress auto-detection
 * on every field it decorates.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JpaEntityGenerationExtensionTest {

    /** The extension under test — stateless. */
    private static final JpaEntityGenerationExtension EXTENSION = new JpaEntityGenerationExtension();

    @Test
    void shouldSuppressAutoDetectionForJakartaColumn() {

        assertThat(EXTENSION.suppressesAutoDetection(annotation("jakarta.persistence.Column"))).isTrue();
    }

    @Test
    void shouldSuppressAutoDetectionForJakartaTransient() {

        assertThat(EXTENSION.suppressesAutoDetection(annotation("jakarta.persistence.Transient"))).isTrue();
    }

    @Test
    void shouldSuppressAutoDetectionForJakartaManyToOne() {

        assertThat(EXTENSION.suppressesAutoDetection(annotation("jakarta.persistence.ManyToOne"))).isTrue();
    }

    @Test
    void shouldNotSuppressAutoDetectionForNonJpaColumn() {

        assertThat(EXTENSION.suppressesAutoDetection(annotation("com.example.Column"))).isFalse();
    }

    @Test
    void shouldNotSuppressAutoDetectionForJakartaAnnotationOutsidePersistencePackage() {

        assertThat(EXTENSION.suppressesAutoDetection(annotation("jakarta.validation.constraints.NotNull"))).isFalse();
    }

    @Test
    void shouldNotSuppressAutoDetectionForJakartaPersistenceAnnotationOutsideMappingSet() {

        assertThat(EXTENSION.suppressesAutoDetection(annotation("jakarta.persistence.Entity"))).isFalse();
    }

    private static SourceAnnotation annotation(final String fqn) {

        return FakeSourceAnnotation.of(fqn);
    }
}

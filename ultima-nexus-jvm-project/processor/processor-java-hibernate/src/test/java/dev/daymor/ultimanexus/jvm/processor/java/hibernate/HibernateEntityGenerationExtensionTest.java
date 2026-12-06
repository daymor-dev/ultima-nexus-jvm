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

package dev.daymor.ultimanexus.jvm.processor.java.hibernate;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for
 * {@link HibernateEntityGenerationExtension#isImplicitBusinessKey(SourceAnnotation)}
 * verifying the dual gate: a {@code @NaturalId} annotation marks an
 * implicit business key only when BOTH its simple name is
 * {@code NaturalId} AND its FQN starts with
 * {@code org.hibernate.annotations}.
 *
 * <p>
 * Regresses if either gate is dropped: a user-defined
 * {@code com.example.NaturalId} would be silently treated as a
 * Hibernate-managed natural id, polluting the generated entity with
 * unwanted {@code @NaturalId} emissions.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HibernateEntityGenerationExtensionTest {

    /** The Hibernate {@code @NaturalId} FQN expected to match. */
    private static final String HIBERNATE_NATURAL_ID_FQN = "org.hibernate.annotations.NaturalId";

    /** The extension under test — stateless. */
    private static final HibernateEntityGenerationExtension EXTENSION = new HibernateEntityGenerationExtension();

    @Test
    void shouldRecogniseHibernateNaturalId() {

        assertThat(EXTENSION.isImplicitBusinessKey(annotation(HIBERNATE_NATURAL_ID_FQN))).isTrue();
    }

    @Test
    void shouldRejectUserDefinedNaturalIdOutsideHibernatePackage() {

        assertThat(EXTENSION.isImplicitBusinessKey(annotation("com.example.NaturalId"))).isFalse();
    }

    @Test
    void shouldRejectDifferentSimpleNameInHibernatePackage() {

        assertThat(EXTENSION.isImplicitBusinessKey(annotation("org.hibernate.annotations.Immutable"))).isFalse();
    }

    private static SourceAnnotation annotation(final String fqn) {

        return FakeSourceAnnotation.of(fqn);
    }
}

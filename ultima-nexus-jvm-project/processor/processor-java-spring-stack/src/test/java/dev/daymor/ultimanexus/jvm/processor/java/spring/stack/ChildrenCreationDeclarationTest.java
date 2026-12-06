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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that a {@code CREATE_WITH_CHILDREN} declaration that can have no effect
 * is reported, and one that can is not.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ChildrenCreationDeclarationTest {

    /** The qualified name of {@code @Relationship}. */
    private static final String RELATIONSHIP = "dev.daymor.ultimanexus.jvm.annotation.Relationship";

    /** The attribute listing the generated features. */
    private static final String GENERATE = "generate";

    /** The feature under test. */
    private static final String FEATURE = "CREATE_WITH_CHILDREN";

    /** The attribute naming the owning field. */
    private static final String MAPPED_BY = "mappedBy";

    /** A collection type. */
    private static final String LIST = "java.util.List";

    /** A type that is no collection. */
    private static final String OTHER = "com.example.Other";

    /** The owning field. */
    private static final String OWNING = "parent";

    /** The qualified name of the declaring type. */
    private static final String PARENT = "com.example.Parent";

    @Test
    void shouldStaySilentWhenTheCollectionIsMappedByTheChild() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        ChildrenCreationDeclaration.check(
            parentWith(LIST,
                FakeSourceAnnotation.of(RELATIONSHIP).with(GENERATE, List.of(FEATURE)).with(MAPPED_BY, OWNING)),
            environment);

        assertThat(environment.recorded().notes()).isEmpty();
    }

    @Test
    void shouldNoteWhenTheCollectionNamesNoOwningField() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        ChildrenCreationDeclaration.check(
            parentWith(LIST, FakeSourceAnnotation.of(RELATIONSHIP).with(GENERATE, List.of(FEATURE))), environment);

        assertThat(environment.recorded().notes()).singleElement()
            .satisfies(note -> assertThat(note).contains(FEATURE).contains(MAPPED_BY));
    }

    @Test
    void shouldNoteWhenThePropertyIsNoCollection() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        ChildrenCreationDeclaration.check(
            parentWith(OTHER,
                FakeSourceAnnotation.of(RELATIONSHIP).with(GENERATE, List.of(FEATURE)).with(MAPPED_BY, OWNING)),
            environment);

        assertThat(environment.recorded().notes()).hasSize(1);
    }

    @Test
    void shouldStaySilentWhenTheFeatureIsNotDeclared() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        ChildrenCreationDeclaration.check(
            parentWith(OTHER, FakeSourceAnnotation.of(RELATIONSHIP).with(GENERATE, List.of("FIND"))), environment);

        assertThat(environment.recorded().notes()).isEmpty();
    }

    private static FakeSourceType parentWith(final String propertyType, final FakeSourceAnnotation relationship) {

        return FakeSourceType.withProperties(PARENT, SourceShape.RECORD,
            List.of(FakeSourceProperty.of("children", propertyType).withAnnotation(relationship)), List.of());
    }
}

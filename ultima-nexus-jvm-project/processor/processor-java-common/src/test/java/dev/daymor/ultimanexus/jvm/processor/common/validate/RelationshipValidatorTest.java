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

package dev.daymor.ultimanexus.jvm.processor.common.validate;

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RelationshipValidator}'s note on a read declared where nothing is
 * generated.
 *
 * <p>
 * The declaration these cover was previously accepted in silence: the endpoint answered
 * {@code 404} and the collection came back {@code null}, with nothing said at compile time. The
 * missing endpoint is a limitation; the silence was the defect.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationshipValidatorTest {

    /** The package the fixture types live in. */
    private static final String PACKAGE_NAME = "com.example";

    /** The target entity every fixture relationship points at. */
    private static final ClassName TARGET = ClassName.get(PACKAGE_NAME, "TrackEntity");

    /** The target source type every fixture relationship points at. */
    private static final ClassName TARGET_SOURCE = ClassName.get(PACKAGE_NAME, "Track");

    /** The inverse field naming the owning side. */
    private static final String INVERSE_FIELD = "album";

    /** The attribute every note names as the way to reach the owning side. */
    private static final String MAPPED_BY = "mappedBy";

    /** The substring identifying the note under test. */
    private static final String NO_ENDPOINT = "generates no endpoint";

    @Test
    void shouldNoteThatFindOnTheInverseManyToManySideGeneratesNothing() {

        // Arrange
        final RelationshipDescriptor inverse
            = relationship(RelationshipDescriptor.Type.MANY_TO_MANY, "tags", reads(true, true));

        // Act
        final List<String> warnings = RelationshipValidator.collectWarnings(inverse);

        // Assert
        assertThat(warnings).as("an inverse many-to-many read must say so, and name the side that works")
            .anySatisfy(warning -> assertThat(warning).contains("FIND and COUNT")
                .contains(NO_ENDPOINT)
                .contains(MAPPED_BY)
                .contains("owning side"));
    }

    @Test
    void shouldNoteThatCountOnTheOneToManySideGeneratesNothing() {

        // Arrange
        final RelationshipDescriptor inverse
            = relationship(RelationshipDescriptor.Type.ONE_TO_MANY, INVERSE_FIELD, reads(false, true));

        // Act
        final List<String> warnings = RelationshipValidator.collectWarnings(inverse);

        // Assert
        assertThat(warnings).as("the note must name the owning to-one that would serve it")
            .anySatisfy(warning -> assertThat(warning).contains("COUNT")
                .contains(NO_ENDPOINT)
                .contains(MAPPED_BY)
                .contains("MANY_TO_ONE"));
    }

    @Test
    void shouldStaySilentOnTheInverseSideWhenTheOwningSideServesTheRead() {

        // Arrange
        final RelationshipDescriptor inverse
            = relationship(RelationshipDescriptor.Type.ONE_TO_MANY, INVERSE_FIELD, reads(true, true));

        // Act
        final List<String> warnings = RelationshipValidator.collectWarnings(inverse, true);

        // Assert
        assertThat(warnings)
            .as("the owning side generates the endpoint now, so a note saying nothing is generated"
                + " would be untrue")
            .noneSatisfy(warning -> assertThat(warning).contains(NO_ENDPOINT));
    }

    @Test
    void shouldStaySilentOnTheOwningManyToManySide() {

        // Arrange
        final RelationshipDescriptor owning
            = relationship(RelationshipDescriptor.Type.MANY_TO_MANY, "", reads(true, true));

        // Act
        final List<String> warnings = RelationshipValidator.collectWarnings(owning);

        // Assert
        assertThat(warnings).as("the owning side does generate these endpoints, so a note would be wrong")
            .noneSatisfy(warning -> assertThat(warning).contains(NO_ENDPOINT));
    }

    @Test
    void shouldStaySilentOnTheToOneReference() {

        // Arrange
        final RelationshipDescriptor toOne
            = relationship(RelationshipDescriptor.Type.MANY_TO_ONE, "", reads(true, false));

        // Act
        final List<String> warnings = RelationshipValidator.collectWarnings(toOne);

        // Assert
        assertThat(warnings).as("a to-one read is served by the record itself, not by a collection endpoint")
            .noneSatisfy(warning -> assertThat(warning).contains(NO_ENDPOINT));
    }

    @Test
    void shouldStaySilentWhenNeitherReadIsDeclared() {

        // Arrange
        final RelationshipDescriptor plain
            = relationship(RelationshipDescriptor.Type.ONE_TO_MANY, INVERSE_FIELD, reads(false, false));

        // Act
        final List<String> warnings = RelationshipValidator.collectWarnings(plain);

        // Assert
        assertThat(warnings).as("nothing was declared, so there is nothing inert to report")
            .noneSatisfy(warning -> assertThat(warning).contains(NO_ENDPOINT));
    }

    private static RelationshipCodegen reads(final boolean find, final boolean count) {

        return new RelationshipCodegen(find, count, false, false, false, false, true);
    }

    private static RelationshipDescriptor relationship(
        final RelationshipDescriptor.Type type, final String mappedBy, final RelationshipCodegen codegen) {

        return new RelationshipDescriptor(new RelationshipKind(type, TARGET, TARGET_SOURCE),
            new RelationshipMapping(!mappedBy.isEmpty(), mappedBy, INVERSE_FIELD, false),
            new RelationshipPersistence(false, List.of(), "", false), codegen);
    }
}

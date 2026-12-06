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

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BackgroundDerivationPrecondition}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BackgroundDerivationPreconditionTest {

    /** The qualified name of the annotation under test. */
    private static final String STORE_FILE_FQN = "dev.daymor.ultimanexus.jvm.annotation.StoreFile";

    /** The container the language generates when the annotation is repeated. */
    private static final String STORE_FILES_FQN = "dev.daymor.ultimanexus.jvm.annotation.StoreFiles";

    /** The {@code name} attribute. */
    private static final String NAME = "name";

    /** The {@code derivedFrom} attribute. */
    private static final String DERIVED_FROM = "derivedFrom";

    /** The {@code derive} attribute. */
    private static final String DERIVE = "derive";

    /** The timing under test. */
    private static final String IN_BACKGROUND = "IN_BACKGROUND";

    /** The uploaded source attachment. */
    private static final String COVER = "cover";

    /** The owner id type every accepted declaration uses. */
    private static final TypeName UUID_ID = TypeName.get(UUID.class);

    @Test
    void shouldAcceptBackgroundDerivationWhenTheJobContractIsPresent() {

        // Arrange
        final FakeSourceEnvironment environment = withJobContract();

        // Act
        final boolean ok = BackgroundDerivationPrecondition.check(UUID_ID, track(backdrop()), environment);

        // Assert
        assertThat(List.of(ok, environment.recorded().errors().isEmpty())).containsOnly(true);
    }

    @Test
    void shouldRejectBackgroundTimingOnAnUploadedAttachment() {

        // Arrange
        final FakeSourceEnvironment environment = withJobContract();

        // Act
        BackgroundDerivationPrecondition.check(UUID_ID,
            track(FakeSourceAnnotation.of(STORE_FILE_FQN).with(NAME, COVER).with(DERIVE, IN_BACKGROUND)), environment);

        // Assert
        assertThat(environment.recorded().errors()).singleElement().asString().contains("is not derived from anything");
    }

    @Test
    void shouldRejectBackgroundDerivationWhenTheJobContractIsMissing() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        BackgroundDerivationPrecondition.check(UUID_ID, track(backdrop()), environment);

        // Assert
        assertThat(environment.recorded().errors()).singleElement().asString().contains("application-contract-job");
    }

    @Test
    void shouldRejectBackgroundDerivationWhenTheOwnerIdCannotBeReadBackFromText() {

        // Arrange
        final FakeSourceEnvironment environment = withJobContract();

        // Act
        BackgroundDerivationPrecondition.check(TypeName.get(Instant.class), track(backdrop()), environment);

        // Assert
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("UUID, Long, Integer and String");
    }

    @Test
    void shouldIgnoreDerivationsRunOnUploadEvenWithoutTheJobContract() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean ok = BackgroundDerivationPrecondition.check(TypeName.get(Instant.class),
            track(FakeSourceAnnotation.of(STORE_FILE_FQN).with(NAME, "coverRendition").with(DERIVED_FROM, COVER)),
            environment);

        // Assert
        assertThat(ok).isTrue();
    }

    private static FakeSourceAnnotation backdrop() {

        return FakeSourceAnnotation.of(STORE_FILE_FQN)
            .with(NAME, "coverBackdrop")
            .with(DERIVED_FROM, COVER)
            .with(DERIVE, IN_BACKGROUND);
    }

    private static FakeSourceEnvironment withJobContract() {

        return FakeSourceEnvironment.builder()
            .withType(FakeSourceType.of(BackgroundDerivationPrecondition.JOB_CONTRACT_TYPE, SourceShape.INTERFACE,
                List.of(), List.of()))
            .build();
    }

    private static FakeSourceType track(final FakeSourceAnnotation declaration) {

        final FakeSourceAnnotation cover
            = FakeSourceAnnotation.of(STORE_FILE_FQN).with(NAME, COVER).with("single", true);

        return FakeSourceType.of("com.example.Track", SourceShape.RECORD, List.of("id"), List.of())
            .withAnnotation(FakeSourceAnnotation.of(STORE_FILES_FQN).with("value", List.of(cover, declaration)));
    }
}

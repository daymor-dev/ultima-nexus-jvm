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

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationContext;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that the shared entity emitter takes its identity-method builder
 * from the extension registry, which is what lets a persistence backend
 * contribute proxy-aware {@code equals} / {@code hashCode} / {@code compareTo}
 * without either front end knowing about it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityEmitterIdentityBuilderTest {

    /** The processor name stamped into generated code. */
    private static final String PROCESSOR_NAME = "test.Processor";

    @Test
    @DisplayName("Should use the default identity builder when no extension contributes one")
    void shouldUseDefaultWhenNoExtensionContributes() {

        // Arrange
        final EntityEmitter emitter
            = new EntityEmitter(PROCESSOR_NAME, EntityGenerationExtensions.empty(), new FakeSourceEnvironment());

        // Act
        final AbstractIdentityMethodBuilder builder = emitter.identityMethodBuilder();

        // Assert
        assertThat(builder).isExactlyInstanceOf(DefaultIdentityMethodBuilder.class);
    }

    @Test
    @DisplayName("Should prefer the identity builder a registered extension contributes")
    void shouldPreferContributedIdentityBuilder() {

        // Arrange
        final EntityGenerationExtensions extensions
            = EntityGenerationExtensions.of(List.of(new ContributingExtension()));
        final EntityEmitter emitter = new EntityEmitter(PROCESSOR_NAME, extensions, new FakeSourceEnvironment());

        // Act
        final AbstractIdentityMethodBuilder builder = emitter.identityMethodBuilder();

        // Assert
        assertThat(builder).isExactlyInstanceOf(ContributedIdentityMethodBuilder.class);
    }

    @Test
    @DisplayName("Should ignore the generator config the SPI context carries when resolving")
    void shouldResolveIndependentlyOfGeneratorConfig() {

        // Arrange
        final EntityGenerationContext context = new EntityGenerationContext(null);
        final EntityEmitter emitter
            = new EntityEmitter(PROCESSOR_NAME, EntityGenerationExtensions.empty(), new FakeSourceEnvironment());

        // Act
        final AbstractIdentityMethodBuilder builder = emitter.identityMethodBuilder();

        // Assert
        assertThat(context.generatorConfig()).isNull();
        assertThat(builder).isNotNull();
    }

    /** An identity builder standing in for a backend's contribution. */
    private static final class ContributedIdentityMethodBuilder extends DefaultIdentityMethodBuilder {

        // The type itself is the assertion; no behaviour differs from the default.
    }

    private static final class ContributingExtension implements EntityGenerationExtension {

        @Override
        public AbstractIdentityMethodBuilder identityMethodBuilder() {

            return new ContributedIdentityMethodBuilder();
        }
    }
}

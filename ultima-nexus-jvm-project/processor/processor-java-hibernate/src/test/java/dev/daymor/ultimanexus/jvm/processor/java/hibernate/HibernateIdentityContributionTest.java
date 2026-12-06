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

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that the proxy-aware identity methods reach the shared entity
 * emitter through the extension SPI.
 *
 * <p>
 * This is the seam the whole backend contract rests on: no front end mentions
 * Hibernate, so a generated entity is proxy-aware only because this extension
 * is discovered and its builder preferred over the default. Asserting the
 * builder's own behaviour elsewhere does not prove it is ever reached.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HibernateIdentityContributionTest {

    @Test
    @DisplayName("Should contribute the proxy-aware identity builder through the SPI")
    void shouldContributeProxyAwareIdentityBuilder() {

        // Arrange
        final HibernateEntityGenerationExtension extension = new HibernateEntityGenerationExtension();

        // Act
        final AbstractIdentityMethodBuilder builder = extension.identityMethodBuilder();

        // Assert
        assertThat(builder).isInstanceOf(HibernateIdentityMethodBuilder.class);
    }

    @Test
    @DisplayName("Should have a registry containing this extension resolve the proxy-aware builder")
    void shouldHaveRegistryResolveContributedBuilder() {

        // Arrange
        final EntityGenerationExtensions extensions
            = EntityGenerationExtensions.of(List.of(new HibernateEntityGenerationExtension()));

        // Act
        final AbstractIdentityMethodBuilder builder = extensions.resolveIdentityMethodBuilder();

        // Assert
        assertThat(builder).isInstanceOf(HibernateIdentityMethodBuilder.class);
    }

    // The processor's own classloader is the one carrying the service files, exactly as the
    // processors load them; the thread-context loader is the build tool's and would not see them.
    @SuppressWarnings("PMD.UseProperClassLoader")
    @Test
    @DisplayName("Should be discovered from the classpath by the service loader")
    void shouldBeDiscoveredByTheServiceLoader() {

        // Arrange
        final EntityGenerationExtensions loaded
            = EntityGenerationExtensions.load(HibernateEntityGenerationExtension.class.getClassLoader());

        // Act
        final AbstractIdentityMethodBuilder builder = loaded.resolveIdentityMethodBuilder();

        // Assert
        assertThat(builder).isInstanceOf(HibernateIdentityMethodBuilder.class);
    }
}

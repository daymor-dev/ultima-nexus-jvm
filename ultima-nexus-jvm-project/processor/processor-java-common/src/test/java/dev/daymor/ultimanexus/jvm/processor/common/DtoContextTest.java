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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DtoContext} verifying the default context and
 * the {@link DtoConfig}-delegating accessors.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DtoContextTest {

    /** A sample validation-group FQN for the create operation. */
    private static final String ON_CREATE = "com.example.OnCreate";

    /** A sample validation-group FQN for the update operation. */
    private static final String ON_UPDATE = "com.example.OnUpdate";

    @Test
    void shouldDefaultToSplitWithNeutralNamingWhenDefault() {

        final DtoContext context = DtoContext.DEFAULT;

        assertThat(context.dtoConfig()).isEqualTo(DtoConfig.DEFAULT);
        assertThat(context.naming()).isEqualTo(DtoNamingConfig.DEFAULT);
        assertThat(context.securityConfig()).isEqualTo(SecurityConfig.disabled());
        assertThat(context.observedConfig()).isEqualTo(ObservedConfig.disabled());
        assertThat(context.loggedConfig()).isEqualTo(LoggedConfig.disabled());
        assertThat(context.cachedConfig()).isEqualTo(CachedConfig.disabled());
        assertThat(context.mode()).isEqualTo(DtoConfig.Mode.SPLIT);
        assertThat(context.validationGroups()).isEqualTo(ValidationGroupsConfig.NONE);
    }

    @Test
    void shouldDelegateModeAndValidationGroupsToDtoConfig() {

        final ValidationGroupsConfig groups
            = new ValidationGroupsConfig(List.of(), List.of(ON_CREATE), List.of(ON_UPDATE));
        final DtoConfig config = new DtoConfig(DtoConfig.Mode.SINGLE, DtoConfig.UserSuppliedClasses.NONE, groups);

        final DtoContext context = new DtoContext(config, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
            ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(), EventsConfig.disabled());

        assertThat(context.mode()).isEqualTo(DtoConfig.Mode.SINGLE);
        assertThat(context.validationGroups()).isSameAs(groups);
    }
}

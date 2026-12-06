/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.configuration.spring.history.r2dbc;

import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.HistoryRestoreRequests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for the restore support {@link R2dbcHistoryAutoConfig} registers: a reactive application does not carry
 * the blocking history configuration, so the reactive restore route needs its request builder from here.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcHistoryRestoreRequestsAutoConfigTest {

    /** The reactive history auto-configuration alone. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(R2dbcHistoryAutoConfig.class));

    @Test
    void shouldRegisterRestoreSupportWhenMapperAndValidatorArePresent() {

        runner.withBean(ObjectMapper.class, () -> JsonMapper.builder().build())
            .withBean(Validator.class, () -> mock(Validator.class))
            .run(context -> assertThat(context).hasSingleBean(HistoryRestoreRequests.class));
    }

    @Test
    void shouldRegisterRestoreSupportWithoutValidatorWhenApplicationValidatesNothing() {

        runner.withBean(ObjectMapper.class, () -> JsonMapper.builder().build())
            .run(context -> assertThat(context).hasSingleBean(HistoryRestoreRequests.class));
    }

    @Test
    void shouldBackOffWhenNoMapperIsPresent() {

        runner.run(context -> assertThat(context).doesNotHaveBean(HistoryRestoreRequests.class));
    }

    @Test
    void shouldKeepTheApplicationsOwnRestoreSupportWhenOneIsDeclared() {

        final HistoryRestoreRequests own = new HistoryRestoreRequests(JsonMapper.builder().build(), null);

        runner.withBean(ObjectMapper.class, () -> JsonMapper.builder().build())
            .withBean(HistoryRestoreRequests.class, () -> own)
            .run(context -> assertThat(context).getBean(HistoryRestoreRequests.class).isSameAs(own));
    }
}

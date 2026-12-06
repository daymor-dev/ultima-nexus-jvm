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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.PersonalDataConfig;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.PersonalFieldConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ClientPrivacyPlanner}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ClientPrivacyPlannerTest {

    /** The method a client calls to read everything held about a subject. */
    private static final String EXPORT_METHOD = "exportSubject";

    /** The method a client calls to remove a subject's data. */
    private static final String ERASE_METHOD = "eraseSubject";

    private static List<ClientOperationDescriptor> planFor(final PersonalDataConfig config) {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();
        ClientPrivacyPlanner.plan(operations, config);
        return operations;
    }

    @Test
    void shouldPlanBothRightsWhenEntityIsTheDataSubject() {

        final List<ClientOperationDescriptor> operations = planFor(new PersonalDataConfig(true, List.of()));

        assertThat(operations).extracting(ClientOperationDescriptor::methodName)
            .containsExactly(EXPORT_METHOD, ERASE_METHOD);
    }

    @Test
    void shouldPlanNothingWhenEntityMerelyHoldsPersonalData() {

        final List<ClientOperationDescriptor> operations
            = planFor(new PersonalDataConfig(false, List.of(new PersonalFieldConfig("email", "", false))));

        assertThat(operations).isEmpty();
    }

    @Test
    void shouldPlanNothingWhenEntityHoldsNoPersonalData() {

        assertThat(planFor(PersonalDataConfig.disabled())).isEmpty();
    }

    @Test
    void shouldReadThroughTheSubjectPathWhenExporting() {

        final ClientOperationDescriptor export = planFor(new PersonalDataConfig(true, List.of())).getFirst();

        assertThat(export.method()).isEqualTo("GET");
        assertThat(export.pathTemplate()).isEqualTo("/privacy/subjects/{subjectId}/export");
        assertThat(export.requestBodyType()).isNull();
    }

    @Test
    void shouldSendTheStrategyWhenErasing() {

        final ClientOperationDescriptor erase = planFor(new PersonalDataConfig(true, List.of())).get(1);

        assertThat(erase.method()).isEqualTo("POST");
        assertThat(erase.pathTemplate()).isEqualTo("/privacy/subjects/{subjectId}/erase");
        assertThat(erase.requestBodyType()).isEqualTo(ClientClassNames.ERASURE_REQUEST);
        assertThat(erase.responseType()).isEqualTo(ClientClassNames.ERASURE_REPORT);
    }
}

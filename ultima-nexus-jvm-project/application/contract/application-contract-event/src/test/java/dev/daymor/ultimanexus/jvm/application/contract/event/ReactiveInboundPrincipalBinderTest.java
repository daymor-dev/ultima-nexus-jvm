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

package dev.daymor.ultimanexus.jvm.application.contract.event;

import java.util.Set;
import java.util.concurrent.Flow;
import java.util.concurrent.SubmissionPublisher;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the no-op reactive principal binder hands the work back untouched.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveInboundPrincipalBinderTest {

    @Test
    @SuppressWarnings("PMD.CloseResource")
    void shouldReturnWorkUnchangedWhenBinderIsNoop() {

        final Flow.Publisher<String> work = new SubmissionPublisher<>();

        final Flow.Publisher<String> bound
            = ReactiveInboundPrincipalBinder.noop().bind(new CliPrincipal("operator", Set.of("PAYROLL")), work);

        assertThat(bound).isSameAs(work);
    }
}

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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.enrichment;

import java.time.Instant;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;

/**
 * A run reference for tests that compare an answer and ignore which run it names.
 */
final class RunRefs {

    /** A run of the stub source. */
    static final RunRef ANY_RUN = RunRef.of(new RunHandle(RunHandle.ENRICHMENT, Stubs.NAME, Instant.EPOCH, 1));

    private RunRefs() {

        // Not instantiable
    }
}

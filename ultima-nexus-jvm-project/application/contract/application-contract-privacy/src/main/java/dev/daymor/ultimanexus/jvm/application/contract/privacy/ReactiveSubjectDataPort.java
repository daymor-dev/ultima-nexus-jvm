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

package dev.daymor.ultimanexus.jvm.application.contract.privacy;

import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;

/**
 * The reactive peer of {@link SubjectDataPort}.
 *
 * <p>
 * Answers the same two rights without blocking a thread, for an application
 * built on the reactive stack. The export is published per record rather
 * than materialised as one document: a subject with a long transaction
 * history produces a large export, and streaming it keeps the memory cost
 * bounded regardless of how much the application holds about them.
 * </p>
 *
 * <p>
 * Expressed over {@link Flow} so the contract stays free of any reactive
 * library, exactly as the framework's other reactive ports are.
 * </p>
 *
 * {@snippet :
 *
 * SubjectRef subject = SubjectRef.of("Customer", customerId.toString());
 *
 * Flow.Publisher<SubjectRecord> records = reactiveSubjectDataPort.export(subject);
 *
 * Flow.Publisher<ErasureReport> erasure = reactiveSubjectDataPort.erase(subject, ErasureStrategy.ANONYMIZE);
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectDataPort
 * @since  0.9.0
 */
public interface ReactiveSubjectDataPort {

    /**
     * Publishes the subject's records as they are read.
     *
     * <p>
     * Completes without emitting when the application holds nothing about
     * the subject — the streaming equivalent of an empty export.
     * </p>
     *
     * @param  subject the data subject to answer for.
     * @return         a publisher of the subject's records.
     */
    Flow.Publisher<SubjectRecord> export(SubjectRef subject);

    /**
     * Removes the subject's personal data, honouring any legal hold.
     *
     * <p>
     * Publishes exactly one report on completion. The erasure runs in a
     * reactive transaction, so it is atomic on this stack too.
     * </p>
     *
     * @param  subject  the data subject to erase.
     * @param  strategy how to remove the data.
     * @return          a publisher of the single erasure report.
     */
    Flow.Publisher<ErasureReport> erase(SubjectRef subject, ErasureStrategy strategy);
}

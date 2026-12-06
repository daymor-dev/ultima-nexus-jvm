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

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;

/**
 * Answers a data subject's access and erasure requests.
 *
 * <p>
 * The two rights this port serves are the ones a person can exercise over
 * data an application holds about them: to receive a copy of it, and to
 * have it removed. Both are answered across the subject's whole reference
 * graph — every entity that reaches the subject entity, not the subject row
 * alone — because that is the scope of the question being asked.
 * </p>
 *
 * <p>
 * The port is vendor-neutral: which persistence backend holds the rows, and
 * whether the application is blocking or reactive, is invisible here. A JPA,
 * jOOQ, or R2DBC application answers the same request through the same
 * contract.
 * </p>
 *
 * {@snippet :
 *
 * SubjectRef subject = SubjectRef.of("Customer", customerId.toString());
 *
 * // Right of access: everything held about them.
 * SubjectExport export = subjectDataPort.export(subject);
 *
 * // Right to erasure: remove it, keeping whatever a legal hold requires.
 * ErasureReport report = subjectDataPort.erase(subject, ErasureStrategy.ANONYMIZE);
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectExport
 * @see    ErasureReport
 * @see    LegalHoldPort
 * @since  0.9.0
 */
public interface SubjectDataPort {

    /**
     * Collects everything the application holds about the subject.
     *
     * <p>
     * Returns an empty export rather than failing when the subject is
     * unknown: "we hold nothing about this person" is a valid and often
     * correct answer to an access request, and is not distinguishable from
     * a typo in a way the framework should guess at.
     * </p>
     *
     * <p>
     * Field restrictions apply to the export as they do to any other read,
     * so the privacy endpoint cannot be used to read around them.
     * </p>
     *
     * @param  subject the data subject to answer for.
     * @return         the subject's data across every referencing entity.
     */
    SubjectExport export(SubjectRef subject);

    /**
     * Removes the subject's personal data, honouring any legal hold.
     *
     * <p>
     * Consults the {@link LegalHoldPort} first and leaves held entities in
     * place, reporting each with its stated reason. When nothing is held
     * the erasure is complete; otherwise the returned report is
     * {@link ErasureReport#isPartial() partial} and names what survived.
     * </p>
     *
     * <p>
     * The erasure is atomic: either every unheld entity is erased or none
     * is. A partial failure would leave the subject's data in a state
     * neither the controller nor the subject could describe.
     * </p>
     *
     * @param  subject  the data subject to erase.
     * @param  strategy how to remove the data.
     * @return          the record of what was erased and what was withheld.
     */
    ErasureReport erase(SubjectRef subject, ErasureStrategy strategy);
}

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

import java.util.List;

/**
 * Declares the data an erasure must leave behind, and why.
 *
 * <p>
 * The framework does not know which records an application is separately
 * obliged to retain — that is a question of the jurisdictions it operates
 * in, the contracts it has signed, and the disputes it is currently party
 * to. This port is where the application answers it. An erasure consults
 * the port first and honours whatever it returns.
 * </p>
 *
 * <p>
 * No implementation is supplied by default, and the absence of one means no
 * holds: an application that declares nothing erases everything. That is the
 * right default because the framework cannot invent a retention rule that
 * would be correct for a given deployment, and a wrong one would silently
 * refuse erasures the controller is legally required to perform.
 * </p>
 *
 * <p>
 * An implementation is consulted on every erasure and should be cheap.
 * Deriving holds from data the application already has — an invoice's date,
 * a case's status — is the usual shape; a per-subject registry table is the
 * other.
 * </p>
 *
 * {@snippet :
 * @Component
 * public class InvoiceRetentionHolds implements LegalHoldPort {
 *
 *     private static final Period TAX_RETENTION = Period.ofYears(7);
 *
 *     private final InvoiceRepository invoices;
 *
 *     public InvoiceRetentionHolds(final InvoiceRepository invoices) {
 *
 *         this.invoices = invoices;
 *     }
 *
 *     @Override
 *     public List<LegalHold> holdsFor(final SubjectRef subject) {
 *
 *         return invoices.findLatestIssuedAt(subject.subjectId())
 *             .filter(issued -> issued.plus(TAX_RETENTION).isAfter(Instant.now()))
 *             .map(issued -> List.of(LegalHold.until("Invoice", "tax-retention", issued.plus(TAX_RETENTION))))
 *             .orElseGet(List::of);
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    LegalHold
 * @see    SubjectDataPort
 * @since  0.9.0
 */
@FunctionalInterface
public interface LegalHoldPort {

    /**
     * Returns the retention obligations that apply to this subject.
     *
     * <p>
     * An empty list means nothing is retained and the erasure proceeds in
     * full. Each returned hold names one entity whose rows survive, with
     * the reason reported back to the caller.
     * </p>
     *
     * @param  subject the data subject an erasure was requested for.
     * @return         the applicable holds, empty when none apply.
     */
    List<LegalHold> holdsFor(SubjectRef subject);
}

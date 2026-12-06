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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * How an erasure removes a data subject's personal data.
 *
 * <p>
 * The three strategies differ in what survives the erasure, and the choice
 * is driven by what the surrounding data still has to support. All three
 * satisfy the same requirement — the personal data stops being readable —
 * so the question is never which one is "safest" but which one leaves the
 * rest of the application intact.
 * </p>
 *
 * <p>
 * The strategy is chosen per erasure request rather than declared on the
 * entity, because the same application legitimately erases different
 * subjects differently: a customer with invoices under tax retention is
 * anonymized, a lead who never transacted is deleted outright.
 * </p>
 *
 * {@snippet :
 * // Keep the rows, clear the person: the common default.
 * subjectDataPort.erase(SubjectRef.of(customerId), ErasureStrategy.ANONYMIZE);
 * }
 *
 * @author Malcolm Rozé
 * @see    PersonalData
 * @since  0.9.0
 */
public enum ErasureStrategy {

    /**
     * Clears the personal fields and keeps the rows.
     *
     * <p>
     * Every field marked {@link PersonalData} is written to {@code null}
     * or to its declared {@link PersonalData#anonymizedAs()} replacement;
     * unmarked fields are untouched. The row survives, so foreign keys
     * still resolve and aggregates over non-identifying columns still add
     * up — an anonymized customer's orders remain valid orders with a
     * valid total, they simply no longer belong to an identifiable person.
     * </p>
     *
     * <p>
     * This is the common default, and the only strategy that satisfies an
     * erasure request without breaking data the application must keep for
     * other lawful reasons.
     * </p>
     */
    ANONYMIZE,

    /**
     * Removes the subject's rows entirely.
     *
     * <p>
     * The subject row and every row that exists only to describe them are
     * deleted. Nothing is left to anonymize because nothing is left. This
     * is the honest answer for data with no independent business meaning —
     * a marketing lead, a newsletter subscription, an abandoned
     * registration.
     * </p>
     *
     * <p>
     * It is the wrong choice wherever a related row must outlive the
     * person: deleting a customer that invoices reference either fails on
     * the constraint or cascades away records the application is legally
     * required to keep.
     * </p>
     */
    HARD_DELETE,

    /**
     * Destroys the subject's encryption key, rendering their encrypted
     * fields permanently unreadable.
     *
     * <p>
     * Fields declared {@link PersonalData#encrypted()} are stored under a
     * key belonging to the subject alone. Erasure destroys that key: the
     * ciphertext remains in place, byte for byte, and can never be read
     * again by anyone — including the operator. Recognised by European
     * supervisory authorities as valid erasure when the cipher is strong
     * and the key destruction is irreversible.
     * </p>
     *
     * <p>
     * This is the strategy for data that cannot be rewritten in place: an
     * append-only ledger, a table replicated to a system that would
     * re-emit the old value, or a backup already taken. Erasure completes
     * without touching a single row, so it reaches copies a
     * {@code SQL UPDATE} never could.
     * </p>
     *
     * <p>
     * It erases only what was encrypted under the key. Personal fields not
     * declared {@code encrypted} are unaffected, so an entity mixing both
     * needs one of the other strategies for the rest.
     * </p>
     */
    CRYPTO_SHRED
}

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

package dev.daymor.ultimanexus.jvm.application.contract.security;

/**
 * What a caller is allowed to see of one restricted field.
 *
 * <p>
 * Read restrictions are decided once, here, and then honoured by every
 * writer that puts a field in front of a caller — JSON, CSV, a
 * spreadsheet, a PDF. Keeping the decision in one place is what stops a
 * new output format from quietly becoming a disclosure hole: a writer
 * that forgets to ask cannot accidentally emit a value it was never
 * entitled to, because obtaining the value at all goes through this
 * verdict.
 * </p>
 *
 * {@snippet :
 * FieldDisclosure disclosure = decisions.decide(InvoiceDto.class, "total");
 *
 * switch (disclosure) {
 *
 *     case VISIBLE -> write(rawValue);
 *     case MASKED -> write(maskedValue);
 *     case HIDDEN -> {
 *
 *         // omit the field entirely
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FieldDisclosureDecisions
 * @since  0.9.0
 */
public enum FieldDisclosure {

    /**
     * The caller may read the field as it is stored, either because the
     * field carries no read restriction or because the caller holds one
     * of the roles that lifts it.
     */
    VISIBLE,

    /**
     * The caller may know the field exists but not its value: the field
     * is written in its masked form.
     */
    MASKED,

    /**
     * The caller may not know the field's value at all: the field is
     * omitted rather than masked.
     *
     * <p>
     * A tabular format must resolve this <em>once for the whole
     * document</em>, from the header row, rather than per row — dropping
     * a cell from some rows and not others would desynchronise every
     * later column. In a self-describing format such as JSON the field
     * is simply absent from each object.
     * </p>
     */
    HIDDEN
}

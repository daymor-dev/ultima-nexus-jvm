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

package dev.daymor.ultimanexus.jvm.application.exception;

import java.io.Serial;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import lombok.Getter;

/**
 * Exception indicating that an erasure could not remove all of a data
 * subject's personal data, because a lawful retention obligation applies.
 *
 * <p>
 * A subject's right to erasure is not unconditional: a controller may be
 * separately obliged to keep certain records — tax law commonly requires
 * invoices for several years, and data under active litigation must be
 * preserved. When such an obligation covers part of what the request would
 * remove, the erasure completes for everything else and this exception
 * reports what survived.
 * </p>
 *
 * <p>
 * It is raised rather than returned quietly because the outcome is not the
 * one the requester asked for, and they are entitled to be told so. The
 * adapter layer maps it to HTTP 409 Conflict: the request is well-formed
 * and was acted on, but the current lawful state of the data conflicts with
 * completing it.
 * </p>
 *
 * <p>
 * The {@code withheldReasons} carry one stated reason per retained entity,
 * so the response distinguishes a lawful retention from a failure to
 * delete — precisely the distinction a supervisory authority asks a
 * controller to demonstrate.
 * </p>
 *
 * {@snippet :
 *
 * // A customer whose invoices are still under tax retention:
 * throw new ErasureWithheldException("Erasure completed except where a retention obligation applies",
 *     List.of("Invoice: tax-retention until 2033-01-01T00:00:00Z"));
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseException
 * @since  0.9.0
 */
@Getter
public class ErasureWithheldException extends BaseException {

    /**
     * Fixed {@code BaseException#getCode()} value carried by every
     * instance — surfaced as the RFC 9457 {@code title} member of the
     * problem-detail body.
     */
    public static final String ERASURE_WITHHELD_CODE = "erasure_withheld";

    @Serial
    private static final long serialVersionUID = 7_318_204_566_913_047_285L;

    /** One stated reason per entity whose rows were lawfully retained. */
    private final List<String> withheldReasons;

    /**
     * Constructs an exception reporting what an erasure lawfully retained.
     *
     * @param message         the human-readable explanation.
     * @param withheldReasons one stated reason per retained entity.
     */
    public ErasureWithheldException(final String message, final List<String> withheldReasons) {

        super(ERASURE_WITHHELD_CODE, message);
        Objects.requireNonNull(withheldReasons, "withheldReasons");
        this.withheldReasons = Collections.unmodifiableList(new ArrayList<>(withheldReasons));
    }
}

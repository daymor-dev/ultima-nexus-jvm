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

package dev.daymor.ultimanexus.jvm.application.contract.enrichment;

import java.util.Objects;

/**
 * A row that was asked for and got no stored value.
 *
 * <p>
 * The source records it, for example with a timestamp on the row, so that its pending query leaves the row alone for
 * a while instead of asking again in the next sweep. The detail is a fixed text or the source's own validation
 * reason, never the model's raw answer.
 * </p>
 *
 * {@snippet :
 *
 * Rejection rejection = new Rejection("42", Rejection.Reason.UNANSWERED, "");
 * }
 *
 * @param  id     the identifier of the row.
 * @param  reason why the row got no value.
 * @param  detail the source's validation reason, empty when there is none.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record Rejection(String id, Reason reason, String detail) {

    /**
     * Rejects {@code null} components.
     *
     * @param id     the identifier of the row.
     * @param reason why the row got no value.
     * @param detail the validation reason.
     */
    public Rejection {

        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(detail, "detail");
    }

    /**
     * Why a row got no value.
     *
     * {@snippet :
     *
     * boolean retryable = rejection.reason() == Rejection.Reason.UNANSWERED;
     * }
     */
    public enum Reason {

        /** The model's answer did not mention the row. */
        UNANSWERED,

        /** The answer for the row failed the source's validation, or its store failed. */
        INVALID,

        /** The batch holding the row was given up after its attempts were spent. */
        GAVE_UP
    }
}

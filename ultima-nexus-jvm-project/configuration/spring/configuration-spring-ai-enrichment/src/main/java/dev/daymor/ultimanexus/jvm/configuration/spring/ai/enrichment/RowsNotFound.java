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

import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentRequestException;

/**
 * The answer of the enqueue route when the source has no row for some identifiers; nothing was queued.
 *
 * <p>
 * The identifiers are the caller's own input, returned so an operator sees which ones to correct.
 * </p>
 *
 * {@snippet :
 *
 * // -> 404 {"code":"row-not-found","message":"The source has no row for some of the identifiers.","ids":["42"]}
 * RowsNotFound body = RowsNotFound.of(List.of("42"));
 * }
 *
 * @param  code    always {@code row-not-found}.
 * @param  message a fixed text.
 * @param  ids     the identifiers no row has.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
public record RowsNotFound(String code, String message, List<String> ids) {

    /**
     * Copies the identifiers.
     *
     * @param code    the error code.
     * @param message the fixed text.
     * @param ids     the identifiers.
     */
    public RowsNotFound {

        ids = List.copyOf(ids);
    }

    /**
     * Creates the body for identifiers no row has.
     *
     * {@snippet :
     *
     * RowsNotFound body = RowsNotFound.of(List.of("42"));
     * }
     *
     * @param  ids the identifiers.
     * @return     the body.
     */
    public static RowsNotFound of(final List<String> ids) {

        return new RowsNotFound("row-not-found", EnrichmentRequestException.Reason.UNKNOWN_ID.message(), ids);
    }
}

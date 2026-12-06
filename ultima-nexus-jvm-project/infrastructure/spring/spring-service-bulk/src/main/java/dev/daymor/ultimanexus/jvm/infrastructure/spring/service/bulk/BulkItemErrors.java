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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk;

import java.net.HttpURLConnection;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemError;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidPatchOperationException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedPatchStrategyException;

/**
 * Maps the exception a per-item bulk write raised to the
 * {@link BulkItemError} carried by the item's failed outcome.
 *
 * <p>
 * The status assignment matches the framework's single-row
 * exception handling so a bulk per-item failure and the equivalent
 * single-row request fail with the same HTTP status:
 * {@link NotFoundException} → {@code 404},
 * {@link InvalidInputException} /
 * {@link InvalidPatchOperationException} → {@code 400},
 * {@link UnsupportedPatchStrategyException} → {@code 415},
 * {@link PreconditionFailedException} → {@code 412}, and anything
 * else → {@code 500}. The {@code BulkResponseEncoder} in the web
 * layer renders each {@link BulkItemError} into the runtime's
 * problem-detail type.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    BulkItemError
 * @since  0.9.0
 */
public final class BulkItemErrors {

    /** Short title for an unclassified per-item failure. */
    private static final String INTERNAL_ERROR_TITLE = "Item processing failed";

    /** Not instantiable — static helper only. */
    private BulkItemErrors() {

        // Not instantiable
    }

    /**
     * Builds the {@link BulkItemError} for an item that failed with
     * {@code throwable}.
     *
     * @param  throwable the exception the per-item write raised;
     *                   never {@code null}.
     * @return           the RFC-7807-shaped item error; never
     *                   {@code null}.
     */
    public static BulkItemError from(final Throwable throwable) {

        final int status = statusOf(throwable);
        final String detail = throwable.getMessage();

        if (status == HttpURLConnection.HTTP_INTERNAL_ERROR) {

            return BulkItemError.of(null, INTERNAL_ERROR_TITLE, status, detail);
        }
        return BulkItemError.of(status, titleOf(status, throwable));
    }

    private static int statusOf(final Throwable throwable) {

        return switch (throwable) {

            case NotFoundException _ -> HttpURLConnection.HTTP_NOT_FOUND;
            case InvalidInputException _ -> HttpURLConnection.HTTP_BAD_REQUEST;
            case InvalidPatchOperationException _ -> HttpURLConnection.HTTP_BAD_REQUEST;
            case UnsupportedPatchStrategyException _ -> HttpURLConnection.HTTP_UNSUPPORTED_TYPE;
            case PreconditionFailedException _ -> HttpURLConnection.HTTP_PRECON_FAILED;
            default -> HttpURLConnection.HTTP_INTERNAL_ERROR;
        };
    }

    private static String titleOf(final int status, final Throwable throwable) {

        final String message = throwable.getMessage();

        if (message == null || message.isBlank()) {

            return "Item failed with HTTP " + status;
        }
        return message;
    }
}

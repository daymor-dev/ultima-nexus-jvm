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

import org.jspecify.annotations.Nullable;

/**
 * Exception indicating that the requested PATCH strategy is not
 * accepted by the targeted resource.
 *
 * <p>
 * {@code UnsupportedPatchStrategyException} is raised by the
 * content-type negotiator when an incoming
 * {@code Content-Type} resolves to a patch strategy that is not
 * present in the per-resource allow-list (typically declared via
 * {@code @Patch(allowed = ...)} on the source record). It carries
 * the fixed error code {@code "unsupported_patch_strategy"} and is
 * typically translated into an HTTP 415 Unsupported Media Type by
 * the adapter layer.
 * </p>
 *
 * {@snippet :
 *
 * if (!allowed.contains(requested)) {
 *
 *     throw new UnsupportedPatchStrategyException(
 *         "Resource accepts only application/json; got application/json-patch+json");
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseException
 * @since  0.9.0
 */
public class UnsupportedPatchStrategyException extends BaseException {

    @Serial
    private static final long serialVersionUID = 8_245_113_904_672_018_345L;

    /**
     * Constructs a new UnsupportedPatchStrategyException with the
     * given message.
     *
     * @param message The error message.
     */
    public UnsupportedPatchStrategyException(final String message) {

        this(message, null);
    }

    /**
     * Constructs a new UnsupportedPatchStrategyException with the
     * given message and cause.
     *
     * @param message The error message.
     * @param cause   The cause of the exception as a Throwable.
     */
    public UnsupportedPatchStrategyException(final String message, @Nullable final Throwable cause) {

        super("unsupported_patch_strategy", message, cause);
    }
}

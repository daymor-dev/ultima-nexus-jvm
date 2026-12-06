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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidPatchOperationException;

/**
 * Strategy-typed parser turning a raw HTTP body into a
 * concrete {@link Patch} variant.
 *
 * <p>
 * One implementation per supported wire format. Implementations
 * are stateless and thread-safe; the configuration layer
 * registers exactly one bean per strategy and the
 * {@link PatchContentTypeNegotiator} routes each request to the
 * right one based on the resolved {@link PatchStrategy}.
 * </p>
 *
 * {@snippet :
 *
 * PatchParser<MergePatch> parser = new MergePatchParser(deserializer);
 *
 * MergePatch patch = parser.parse(httpBody);
 * }
 *
 * @param  <T> The concrete {@link Patch} variant produced by this
 *             parser.
 * @author     Malcolm Rozé
 * @see        PatchContentTypeNegotiator
 * @since      0.9.0
 */
public interface PatchParser<T extends Patch> {

    /**
     * Returns the wire-format strategy this parser handles.
     *
     * <p>
     * Used by the negotiator to look up the right parser at
     * dispatch time without {@code instanceof} checks.
     * </p>
     *
     * @return The {@link PatchStrategy} backing this parser.
     */
    PatchStrategy strategy();

    /**
     * Parses the given raw HTTP body into a {@link Patch}.
     *
     * @param  body                           Raw HTTP body bytes
     *                                        (never {@code null}; an
     *                                        empty array is valid for
     *                                        strategies that accept
     *                                        empty patches).
     * @return                                The parsed patch.
     * @throws InvalidPatchOperationException When the body violates
     *                                        the wire-format
     *                                        contract (RFC 6902 §4
     *                                        for JSON Patch, RFC
     *                                        7396 for Merge Patch,
     *                                        JSON parse errors for
     *                                        partial-DTO).
     */
    T parse(byte[] body);
}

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

package dev.daymor.ultimanexus.jvm.adapter.input.link;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.link.LinkRequest;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

/**
 * Bundle of the six {@link Adaptable} pipelines a
 * {@link StubLinkAdapter} needs. Tests start from
 * {@link #defaults()} and swap a single pipeline via the
 * {@code with*} helpers to exercise per-stage failures.
 *
 * @param  linkInput    Link input-side pipeline.
 * @param  linkOutput   Link output-side pipeline.
 * @param  unlinkInput  Unlink input-side pipeline.
 * @param  unlinkOutput Unlink output-side pipeline.
 * @param  existsInput  ExistsLink input-side pipeline.
 * @param  existsOutput ExistsLink output-side pipeline.
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
record Pipelines(
    Adaptable<LinkParams, LinkRequest<TestIdentifiable<Integer>, TestIdentifiable<Integer>, String>, String> linkInput,
    Adaptable<Void, String, String> linkOutput, Adaptable<LinkParams, String, String> unlinkInput,
    Adaptable<Void, String, String> unlinkOutput, Adaptable<LinkParams, String, String> existsInput,
    Adaptable<Boolean, String, String> existsOutput) {

    /** Owner identifier baked into the default request shape. */
    static final int OWNER_ID = 7;

    /** Target identifier baked into the default request shape. */
    static final int TARGET_ID = 13;

    /** Composite key produced by every default input pipeline. */
    static final String KEY = OWNER_ID + ":" + TARGET_ID;

    /** Sentinel response returned by the default link / unlink output pipeline. */
    static final String NO_CONTENT = "no-content";

    /** Sentinel response when {@code existsLink} returns {@code true}. */
    static final String EXISTS_TRUE = "exists:true";

    /** Sentinel response when {@code existsLink} returns {@code false}. */
    static final String EXISTS_FALSE = "exists:false";

    static Pipelines defaults() {

        return new Pipelines(Adaptable.from(Pipelines::toLinkRequest), Adaptable.from(ignored -> NO_CONTENT),
            Adaptable.from(Pipelines::toKey), Adaptable.from(ignored -> NO_CONTENT), Adaptable.from(Pipelines::toKey),
            Adaptable.from(Pipelines::renderExists));
    }

    Pipelines withLinkInput(
        final Adaptable<LinkParams, LinkRequest<TestIdentifiable<Integer>, TestIdentifiable<Integer>, String>,
            String> replacement) {

        return new Pipelines(replacement, linkOutput, unlinkInput, unlinkOutput, existsInput, existsOutput);
    }

    Pipelines withLinkOutput(final Adaptable<Void, String, String> replacement) {

        return new Pipelines(linkInput, replacement, unlinkInput, unlinkOutput, existsInput, existsOutput);
    }

    private static LinkRequest<TestIdentifiable<Integer>, TestIdentifiable<Integer>, String> toLinkRequest(
        final LinkParams params) {

        return new LinkRequest<>(new TestIdentifiable<>(params.ownerId()), new TestIdentifiable<>(params.targetId()),
            params.ownerId() + ":" + params.targetId());
    }

    private static String toKey(final LinkParams params) {

        return params.ownerId() + ":" + params.targetId();
    }

    private static String renderExists(final Boolean flag) {

        if (Boolean.TRUE.equals(flag)) {

            return EXISTS_TRUE;
        }
        return EXISTS_FALSE;
    }
}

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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.Rejection;

/**
 * What happened to one row.
 *
 * @param rejection why the row got no value, or {@code null} when it was stored.
 */
record Outcome(@Nullable Rejection rejection) {

    /** The outcome of a stored row. */
    static final Outcome STORED = new Outcome(null);

    static Outcome rejected(final Rejection rejection) {

        return new Outcome(rejection);
    }
}

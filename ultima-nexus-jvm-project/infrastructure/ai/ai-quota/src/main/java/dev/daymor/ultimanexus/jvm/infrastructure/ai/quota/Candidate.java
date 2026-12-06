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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.quota;

/**
 * A model together with the counter a request is counted against.
 *
 * @param limits the model's limits.
 * @param kind   which counter applies.
 */
record Candidate(ModelLimits limits, AiKind kind) {

    String model() {

        return limits.id();
    }

    int requestCap(final double safetyMargin) {

        return (int) Math.floor(limits.rpd() * safetyMargin);
    }

    int usedBy(final AiUsageLedger.Usage usage) {

        if (kind == AiKind.EMBEDDING) {

            return usage.embedRequests();
        }

        return usage.requests();
    }
}

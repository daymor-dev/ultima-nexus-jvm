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
 * What one governed call may still retry: the parse of a structured answer, and the move to the next model after an
 * outage of the provider.
 *
 * @param parse    how many times an answer that did not parse may be asked again.
 * @param overload how many times an outage of the provider may move the call to the next model.
 */
record CallRetries(int parse, int overload) {

    CallRetries afterParse() {

        return new CallRetries(parse - 1, overload);
    }

    CallRetries afterOverload() {

        return new CallRetries(parse, overload - 1);
    }
}

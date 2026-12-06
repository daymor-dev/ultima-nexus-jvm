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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;

/**
 * Remembers the prompts the fake model received, so a test can assert what was, and was not, sent to it.
 *
 * <p>
 * It is a bean of its own because the quota governor replaces the AI port bean by a wrapper: a test cannot inject the
 * fake model by its class, and reads this log instead.
 * </p>
 *
 * {@snippet :
 *
 * assertThat(log.prompts()).hasSize(2);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
class PromptLog {

    /** The prompts received. */
    private final List<AiPrompt> received = Collections.synchronizedList(new ArrayList<>());

    void record(final AiPrompt prompt) {

        received.add(prompt);
    }

    List<AiPrompt> prompts() {

        return List.copyOf(received);
    }

    void forget() {

        received.clear();
    }
}

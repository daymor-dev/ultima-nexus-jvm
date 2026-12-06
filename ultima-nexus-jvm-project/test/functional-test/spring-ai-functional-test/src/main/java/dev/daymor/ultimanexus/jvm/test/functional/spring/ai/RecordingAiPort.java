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

package dev.daymor.ultimanexus.jvm.test.functional.spring.ai;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiStructuredPort;

/**
 * An {@link AiCompletionPort} and {@link AiStructuredPort} that records every
 * prompt and answers it deterministically, so a functional test exercises the
 * real {@code @CallAi} write path without calling a model.
 *
 * <p>
 * The generated stack reaches the model through these neutral ports, so
 * substituting them leaves every layer above — controller, input adapter,
 * service, output port, output adapter — running exactly as it does in
 * production. Only the model call is replaced. The recorded prompts let a test
 * assert that the model was asked for what the entity's {@code @CallAi}
 * directive declared.
 * </p>
 *
 * <p>
 * A {@code COMPLETION} directive gets {@link #STUB_COMPLETION} back. A
 * {@code STRUCTURED} directive asks the model to fill an application type the
 * stub cannot invent, so it fails with a message naming the fix rather than
 * injecting {@code null} into the write.
 * </p>
 *
 * {@snippet :
 * @SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
 * @Import({
 *     PostgresContainerTestConfig.class, AiStubTestConfig.class
 * })
 * class SummaryFT {
 *
 *     @Autowired
 *     private RecordingAiPort ai;
 *
 *     @Test
 *     void shouldPromptTheModelWhenSaving() {
 *
 *         // ... POST /api/summaries ...
 *         assertThat(ai.prompts()).singleElement()
 *             .satisfies(prompt -> assertThat(prompt.model()).isEqualTo("summarizer"));
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    AiStubTestConfig
 * @since  0.9.0
 */
public final class RecordingAiPort implements AiCompletionPort, AiStructuredPort {

    /** The completion the stub returns for every prompt. */
    public static final String STUB_COMPLETION = "stub-completion";

    /** Every prompt the application sent through these ports, in call order. */
    private final List<AiPrompt> recorded = new CopyOnWriteArrayList<>();

    @Override
    public String complete(final AiPrompt prompt) {

        recorded.add(prompt);
        return STUB_COMPLETION;
    }

    @Override
    public <T> T complete(final AiPrompt prompt, final Class<T> type) {

        recorded.add(prompt);

        if (type.isInstance(STUB_COMPLETION)) {

            return type.cast(STUB_COMPLETION);
        }
        throw new UnsupportedOperationException("The functional-test AI stub cannot synthesise a "
            + type.getName()
            + ". Register your own AiStructuredPort bean in the test context to "
            + "supply the value a structured @CallAi should produce.");
    }

    /**
     * Returns every prompt the application sent, in call order.
     *
     * @return an unmodifiable view of the recorded prompts.
     */
    public List<AiPrompt> prompts() {

        return Collections.unmodifiableList(recorded);
    }

    /** Discards the recorded prompts, so each test starts from a clean slate. */
    public void reset() {

        recorded.clear();
    }
}

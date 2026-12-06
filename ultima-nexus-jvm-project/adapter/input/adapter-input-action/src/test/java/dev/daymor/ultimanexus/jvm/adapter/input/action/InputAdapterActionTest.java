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

package dev.daymor.ultimanexus.jvm.adapter.input.action;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.action.Invocable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputAdapterAction}: the wire-to-command,
 * invoke, result-to-response pipeline.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputAdapterActionTest {

    /** Prefix the output adapter applies to the domain result. */
    private static final String RESPONSE_PREFIX = "response:";

    /** The wire input the doubling action receives. */
    private static final String INPUT = "21";

    /** The command value parsed from the wire input. */
    private static final int COMMAND = 21;

    /** The doubled result the action produces. */
    private static final int DOUBLED = 42;

    // An action adapter whose use case doubles the command integer; the
    // input adapter parses the wire string into the command, and the
    // output adapter renders the domain result as a response string.
    private static InputAdapterAction<String, Integer, Integer, String> doublingAdapter() {

        return new InputAdapterAction<>() {

            @Override
            public Invocable<Integer, Integer> getInvocable() {

                return command -> command * 2;
            }

            @Override
            public Adaptable<String, Integer, String> actionInputAdapters() {

                return Adaptable.from(Integer::parseInt);
            }

            @Override
            public Adaptable<Integer, String, String> actionOutputAdapters() {

                return Adaptable.from(result -> RESPONSE_PREFIX + result);
            }
        };
    }

    @Test
    void shouldMapInvokeAndRenderThroughThePipeline() {

        final String response = doublingAdapter().invoke(INPUT);

        assertThat(response).isEqualTo(RESPONSE_PREFIX + DOUBLED);
    }

    @Test
    void shouldInvokeTheUseCaseDirectlyForOneCommand() {

        assertThat(doublingAdapter().invokeAction(COMMAND)).isEqualTo(DOUBLED);
    }
}

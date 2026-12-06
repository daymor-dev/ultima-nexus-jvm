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
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Flow;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUsage;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiStructuredPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * A fake model that answers a genre from a word in the title, so the example needs no provider and no key.
 *
 * <p>
 * "jazz" or "rock" in a title gives that genre, "skip" in a title leaves the track unanswered, and any other title
 * gets a genre outside the application's vocabulary. A real application declares the starter's AI port instead; the
 * quota governor wraps whichever port bean the application has, this one included.
 * </p>
 *
 * {@snippet :
 *
 * // "Jazz at night" -> jazz, "Rock anthem" -> rock, "skip me" -> no answer, "Polka" -> polka (refused later)
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
class FakeGenreModel implements ReactiveAiCompletionPort, ReactiveAiStructuredPort {

    /** One data line: the id and the title. */
    private static final Pattern LINE = Pattern.compile("\"id\":\"([^\"]+)\",\"title\":\"([^\"]*)\"");

    /** The prompt tokens the fake model reports for a batch. */
    private static final int PROMPT_TOKENS = 40;

    /** The answer tokens the fake model reports for a batch. */
    private static final int ANSWER_TOKENS = 10;

    /** The genre of a title with "jazz" in it. */
    private static final String JAZZ = "jazz";

    /** The genre of a title with "rock" in it. */
    private static final String ROCK = "rock";

    /** Where the engine starts the reference rows; the fake answers them wrongly on purpose. */
    private static final String REFERENCE = "REFERENCE (";

    /** The genre outside the application's vocabulary. */
    private static final String POLKA = "polka";

    /** Remembers the prompts for the tests. */
    private final PromptLog log;

    /**
     * Creates the model.
     *
     * @param promptLog where the prompts received are kept.
     */
    FakeGenreModel(final PromptLog promptLog) {

        this.log = promptLog;
    }

    @Override
    public Flow.Publisher<String> complete(final AiPrompt prompt) {

        return ReactorFlow.toFlow(Mono.error(new UnsupportedOperationException("The fake model only answers genres.")));
    }

    @Override
    public <T> Flow.Publisher<AiResponse<T>> complete(final AiPrompt prompt, final Class<T> type) {

        log.record(prompt);

        final List<GenreAnswer.TrackGenre> answers = new ArrayList<>();
        final String user = prompt.user();
        final int cut = user.indexOf(REFERENCE);
        final Matcher lines = LINE.matcher(user);

        while (lines.find()) {

            final String title = lines.group(2).toLowerCase(Locale.ROOT);

            if (cut >= 0 && lines.start() > cut) {

                answers.add(new GenreAnswer.TrackGenre(lines.group(1), POLKA));
            } else if (!title.contains("skip")) {

                answers.add(new GenreAnswer.TrackGenre(lines.group(1), genreOf(title)));
            }
        }
        return ReactorFlow.toFlow(Mono.just(new AiResponse<>(type.cast(new GenreAnswer(answers)),
            AiUsage.of(PROMPT_TOKENS, ANSWER_TOKENS), "fake-genre-model")));
    }

    private static String genreOf(final String title) {

        if (title.contains(JAZZ)) {

            return JAZZ;
        }

        if (title.contains(ROCK)) {

            return ROCK;
        }
        return POLKA;
    }
}

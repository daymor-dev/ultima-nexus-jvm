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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.jobs;

import java.util.concurrent.Flow;

import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveSystemActorRunner;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Stores a label through the generated service, as a system actor.
 *
 * <p>
 * The job runs with nobody signed in. It reaches the generated {@code LabelService}
 * through {@link ReactiveSystemActorRunner} as {@value #ACTOR}, declared in
 * {@code application.properties} with the roles it may use, instead of writing the
 * row with hand-written SQL. The service validates the label, publishes its events
 * and applies the ownership rules to the actor, and the entry is audited on the
 * system actor logger.
 * </p>
 *
 * {@snippet :
 *
 * jobQueue.enqueue(JobRequest.of(LabelWriter.KIND, "rock", "rock"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
public final class LabelWriter implements ReactiveJobHandler {

    /** The kind label writes are enqueued under. */
    public static final String KIND = "label.write";

    /** The declared system actor the job acts as. */
    public static final String ACTOR = "labeler";

    /** The generated reactive label service. */
    private final LabelService labels;

    /** Runs reactive work as a declared system actor. */
    private final ReactiveSystemActorRunner actors;

    /**
     * Creates the handler.
     *
     * @param labelService the generated reactive label service.
     * @param actorRunner  the runner of work as a system actor.
     */
    public LabelWriter(final LabelService labelService, final ReactiveSystemActorRunner actorRunner) {

        this.labels = labelService;
        this.actors = actorRunner;
    }

    @Override
    public JobDefinition definition() {

        return JobDefinition.of(KIND);
    }

    @Override
    public Flow.Publisher<Void> handle(final Job job) {

        return ReactorFlow.toFlow(
            ReactorFlow.toMono(actors.as(ACTOR, () -> labels.save(LabelEntity.builder().text(job.payload()).build())))
                .then());
    }
}

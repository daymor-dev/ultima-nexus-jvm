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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Opt-in custom batch job for a generated CRUD entity.
 *
 * <p>
 * Presence of {@code @BatchJob} on the spec record (or class) wires the
 * generated stack with a Spring Batch chunk job whose reader, optional
 * processor, and writer are application-supplied beans referenced by name, plus
 * a trigger endpoint — {@code POST /{path}/batch/{name}} — that launches the job
 * asynchronously and answers {@code 202 Accepted} with a {@code Location}
 * pointing at the job-status resource. This is the escape hatch for any source
 * or sink the framework does not special-case (a REST API, a bespoke reader):
 * the framework generates the chunk step, the trigger, and the async tracking;
 * the application provides only the reader / writer beans.
 * </p>
 *
 * <p>
 * The annotation is repeatable, so an entity can expose several custom jobs
 * under distinct {@link #name() names}. The step receives the referenced beans
 * by name, each typed on the entity's domain model: an
 * {@code ItemReader<{Entity}Model>}, an {@code ItemWriter<{Entity}Model>} and,
 * when named, an {@code ItemProcessor<{Entity}Model, {Entity}Model>}. A stateful
 * reader should be {@code @StepScope} so every launch reads afresh.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @BatchJob(name = "reindex", reader = "customerSearchReader", writer = "customerIndexWriter")
 * public record Customer(@Nullable UUID id, String name, String email) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    BatchJobs
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
@Repeatable(BatchJobs.class)
public @interface BatchJob {

    /**
     * The job name, forming the trigger path {@code /{path}/batch/{name}} and
     * the registered Spring Batch job bean name.
     *
     * @return the job name
     */
    String name();

    /**
     * The bean name of the application-supplied {@code ItemReader} the chunk
     * step reads from.
     *
     * @return the reader bean name
     */
    String reader();

    /**
     * The bean name of the application-supplied {@code ItemWriter} the chunk
     * step writes to.
     *
     * @return the writer bean name
     */
    String writer();

    /**
     * The bean name of an optional application-supplied {@code ItemProcessor}
     * applied between the reader and the writer.
     *
     * <p>
     * When empty (the default), no processor is wired and items flow straight
     * from the reader to the writer.
     * </p>
     *
     * @return the processor bean name, or empty for none
     */
    String processor() default "";

    /**
     * The chunk size — the number of items read, processed, and written in one
     * transaction before the next chunk starts.
     *
     * @return the chunk size; defaults to {@code 100}
     */
    int chunkSize() default 100;
}

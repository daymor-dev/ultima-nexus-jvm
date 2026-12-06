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
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Container for repeated {@link BatchJob} declarations on an entity type.
 *
 * <p>
 * Java synthesises this container when more than one {@code @BatchJob} is
 * declared on the same entity; it is not written by hand. Declaring several
 * custom jobs under distinct names is the supported way to expose more than one
 * bespoke batch pipeline for the same entity.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @BatchJob(name = "reindex", reader = "customerSearchReader", writer = "customerIndexWriter")
 * @BatchJob(name = "archive", reader = "customerReader", writer = "customerArchiveWriter")
 * public record Customer(@Nullable UUID id, String name, String email) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    BatchJob
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface BatchJobs {

    /**
     * The repeated custom-job declarations on the entity type.
     *
     * @return the custom batch jobs
     */
    BatchJob[] value();
}

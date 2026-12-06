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
 * One step of a {@link Wizard} — a titled group of the form's fields.
 *
 * <p>
 * It is only meaningful inside {@code @Wizard}, which is why it carries no
 * behaviour of its own: a step is the grouping, and the wizard is the sequence.
 * </p>
 *
 * {@snippet :
 * @Wizard(steps = @Step(title = "Basics", fields = {
 *     "title", "body"
 * }))
 * public record BlogPost(@Nullable UUID id, String title, String body) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Wizard
 * @since  0.9.0
 */
@Target(ElementType.ANNOTATION_TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface Step {

    /**
     * The heading the step shows.
     *
     * @return the step's title.
     */
    String title();

    /**
     * The fields the step collects, in the order given.
     *
     * @return the step's field names.
     */
    String[] fields();
}

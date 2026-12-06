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
 * Splits an entity's generated form into ordered steps.
 *
 * <p>
 * A form with many fields is a wall of inputs. {@code @Wizard} groups them into
 * the steps a user actually moves through, and every renderer derives its own
 * multi-step form from the same declaration — the Vaadin form, the htmx
 * fragment, and the Compose screen alike.
 * </p>
 *
 * <p>
 * The record is still saved once, at the end: the steps shape how the fields
 * are <em>presented</em>, not how many requests reach the backend. A field left
 * out of every step still appears, in a final step of its own, so adding a field
 * to the entity can never make it silently unreachable.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @GenerateFrontend
 * @Wizard(steps = {
 *     @Step(title = "Basics", fields = {
 *         "title", "body"
 *     }), @Step(title = "Publishing", fields = {
 *         "status", "publishAt"
 *     }),
 * })
 * public record BlogPost(@Nullable UUID id, String title, String body, Status status, Instant publishAt) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Step
 * @see    GenerateFrontend
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface Wizard {

    /**
     * The ordered steps the form is split into.
     *
     * @return the steps, in the order the user moves through them.
     */
    Step[] steps();
}

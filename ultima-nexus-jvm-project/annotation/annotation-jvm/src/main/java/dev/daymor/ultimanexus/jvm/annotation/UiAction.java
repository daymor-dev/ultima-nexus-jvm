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
 * Shapes how a business action appears in the generated frontend.
 *
 * <p>
 * An {@link Action} method already becomes a control on the generated views —
 * the frontend derives its label from the method name and renders it beside the
 * record it acts on. {@code @UiAction} states the presentation instead of
 * deriving it: the wording a user reads, whether the action asks for
 * confirmation first, and whether it is offered at all.
 * </p>
 *
 * <p>
 * It is a separate annotation from {@link Action} because the two answer
 * different questions — that one says what the action does and how it is
 * reached over the wire, this one says how it looks. An action with no
 * {@code @UiAction} still renders, so adding one is always a refinement rather
 * than a prerequisite.
 * </p>
 *
 * {@snippet :
 *
 * @Action(method = "POST")
 * @UiAction(label = "Archive this post", confirm = true)
 * public void archive() {
 *
 *     this.archived = true;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    Action
 * @see    GenerateFrontend
 * @since  0.9.0
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.CLASS)
public @interface UiAction {

    /**
     * The wording the control shows. Defaults to the empty string, which
     * derives a label from the method name ({@code archivePost} becomes
     * {@code "Archive Post"}).
     *
     * @return the control's label.
     */
    String label() default "";

    /**
     * Whether the action asks for confirmation before it runs. Defaults to
     * {@code false}.
     *
     * @return whether to confirm first.
     */
    boolean confirm() default false;

    /**
     * The feature flag the control is shown behind. Defaults to the empty
     * string, which always shows it.
     *
     * @return the feature-flag key gating the control.
     */
    String featureFlag() default "";

    /**
     * Whether the action is offered by the frontend at all. Defaults to
     * {@code true}; set it to {@code false} to keep an endpoint that the
     * generated views do not surface.
     *
     * @return whether to render a control for the action.
     */
    boolean rendered() default true;
}

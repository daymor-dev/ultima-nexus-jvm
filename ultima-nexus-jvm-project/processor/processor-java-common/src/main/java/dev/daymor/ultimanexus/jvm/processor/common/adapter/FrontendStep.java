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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * One titled group of a multi-step generated form.
 *
 * <p>
 * The step names its fields rather than holding them, because a renderer
 * resolves each name against the view model it already has — the same field
 * carries its type, label and editability whether or not a wizard groups it.
 * </p>
 *
 * {@snippet :
 *
 * for (FrontendStep step: view.shape().steps()) {
 *
 *     // render a page titled step.title() holding step.fields()
 * }
 * }
 *
 * @param  title  the heading the step shows.
 * @param  fields the field names the step collects, in order.
 * @author        Malcolm Rozé
 * @see           FrontendViewShape
 * @since         0.9.0
 */
public record FrontendStep(String title, List<String> fields) {

    /**
     * Canonical constructor enforcing non-null components and defensively
     * copying the field names while preserving their order.
     *
     * @param title  the heading the step shows.
     * @param fields the field names the step collects.
     */
    public FrontendStep {

        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(fields, "fields");
        fields = Collections.unmodifiableList(new ArrayList<>(fields));
    }
}

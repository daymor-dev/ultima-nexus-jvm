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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiChildRow;

/**
 * What a posted ordered-children editor asks for.
 *
 * {@snippet :
 *
 * HtmxChildrenSubmission submission = HtmxChildren.read(params, accessor.fields());
 * }
 *
 * @param  rows the working list after the viewer's action.
 * @param  save whether the list is to be stored.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
public record HtmxChildrenSubmission(List<UiChildRow> rows, boolean save) {

    /**
     * Canonical constructor copying the rows.
     *
     * @param rows the working list.
     * @param save whether the list is to be stored.
     */
    public HtmxChildrenSubmission {

        rows = List.copyOf(rows);
    }
}

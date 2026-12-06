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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.Objects;

/**
 * One value a list filter offers: the identifier a selection carries, and the label a person reads.
 *
 * {@snippet :
 *
 * FrontendOption critical = new FrontendOption("CRITICAL", "CRITICAL");
 * }
 *
 * @param  id    the identifier the selection carries — an enum constant's name, or a related row's identifier.
 * @param  label what the value is shown as.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public record FrontendOption(String id, String label) {

    /**
     * Canonical constructor rejecting absent parts.
     *
     * @param id    the identifier.
     * @param label the label.
     */
    public FrontendOption {

        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(label, "label");
    }
}

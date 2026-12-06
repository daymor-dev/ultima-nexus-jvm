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

package dev.daymor.ultimanexus.jvm.application.contract.client;

import java.util.Objects;

/**
 * One input of a row of an ordered-children editor.
 *
 * {@snippet :
 *
 * ClientChildField title = new ClientChildField("title", "Title", true);
 * }
 *
 * @param  name     the child's property name.
 * @param  label    the input's label.
 * @param  required whether the input must carry a value.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record ClientChildField(String name, String label, boolean required) {

    /**
     * Canonical constructor rejecting absent parts.
     *
     * @param name     the property name.
     * @param label    the label.
     * @param required whether a value is required.
     */
    public ClientChildField {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(label, "label");
    }
}

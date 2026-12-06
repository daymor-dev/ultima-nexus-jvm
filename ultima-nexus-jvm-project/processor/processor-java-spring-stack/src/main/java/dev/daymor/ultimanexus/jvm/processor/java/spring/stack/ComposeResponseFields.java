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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

/**
 * Selects the fields a generated multiplatform screen may read from the response model.
 *
 * <p>
 * A to-many relationship is never part of the response a client receives: the collection is written one member at a
 * time through the link endpoints and would force the whole related set to load with every row. The multiplatform
 * response model therefore has no member for it, and a list or detail screen that read it would not compile. The
 * links are read from the offline repository's link set instead.
 * </p>
 *
 * {@snippet :
 *
 * List<FrontendFieldModel> shown = ComposeResponseFields.readable(view.detailFields());
 * }
 *
 * @author Malcolm Rozé
 * @see    KmpDtoGenerator
 * @since  0.9.0
 */
final class ComposeResponseFields {

    private ComposeResponseFields() {

        // Not instantiable
    }

    /**
     * The fields of a view the response model carries.
     *
     * @param  fields the view's fields.
     * @return        the fields that are not a to-many relationship, in their order.
     */
    static List<FrontendFieldModel> readable(final List<FrontendFieldModel> fields) {

        return fields.stream().filter(field -> !field.link().toMany()).toList();
    }
}

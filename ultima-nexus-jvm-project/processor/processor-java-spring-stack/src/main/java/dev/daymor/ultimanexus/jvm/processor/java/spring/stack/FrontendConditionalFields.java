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

import java.util.function.Function;

import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

/**
 * What a field shown with a to-one relationship adds to the generated web forms: its declaration says which
 * relationship it is shown with, and its submitted value is ignored while that relationship is empty.
 *
 * {@snippet :
 *
 * CodeBlock declaration = FrontendConditionalFields.gated(field, CodeBlock.of("new HtmxField<>(...)"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendConditionalFields {

    private FrontendConditionalFields() {

        // Not instantiable
    }

    /**
     * Declares a field shown only once its relationship is chosen, when it is.
     *
     * @param  field       the form field.
     * @param  declaration the field's declaration.
     * @return             the declaration, gated on the relationship when the field is conditional.
     */
    static CodeBlock gated(final FrontendFieldModel field, final CodeBlock declaration) {

        if (!field.presentation().conditional()) {

            return declaration;
        }
        return CodeBlock.of("$L.shownWith($S)", declaration, field.presentation().shownWith());
    }

    /**
     * Assembles a field shown with a relationship as {@code null} while that relationship is empty, so a value the
     * browser or a crafted request still carries for it is ignored.
     *
     * @param  field the form field.
     * @param  value the field's value expression.
     * @param  rawOf reads the submitted text of another field of the form, by name.
     * @return       the expression, guarded by the relationship when the field is conditional.
     */
    static CodeBlock guarded(
        final FrontendFieldModel field, final CodeBlock value, final Function<String, CodeBlock> rawOf) {

        if (!field.presentation().conditional()) {

            return value;
        }
        final CodeBlock relation = rawOf.apply(field.presentation().shownWith());
        return CodeBlock.of("$L == null || $L.isBlank() ? null : $L", relation, relation, value);
    }
}

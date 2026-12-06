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

package dev.daymor.ultimanexus.jvm.processor.common.action;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceMethod;

/**
 * Reads a {@code @UiAction} annotation into a neutral
 * {@link ActionPresentation}.
 *
 * <p>
 * A method that declares none resolves to {@link ActionPresentation#DERIVED},
 * so an action still renders with the label the frontend derives from its name.
 * </p>
 *
 * {@snippet :
 *
 * ActionPresentation presentation = SourceActionPresentationReader.read(method);
 * }
 *
 * @author Malcolm Rozé
 * @see    ActionPresentation
 * @since  0.9.0
 */
final class SourceActionPresentationReader {

    /** The {@code @UiAction} annotation FQN. */
    private static final String UI_ACTION_FQN = "dev.daymor.ultimanexus.jvm.annotation.UiAction";

    /** The {@code @UiAction} label attribute name. */
    private static final String LABEL_ATTR = "label";

    /** The {@code @UiAction} confirm attribute name. */
    private static final String CONFIRM_ATTR = "confirm";

    /** The {@code @UiAction} feature-flag attribute name. */
    private static final String FEATURE_FLAG_ATTR = "featureFlag";

    /** The {@code @UiAction} rendered attribute name. */
    private static final String RENDERED_ATTR = "rendered";

    private SourceActionPresentationReader() {

        // Not instantiable
    }

    /**
     * Reads the method's {@code @UiAction} into a neutral presentation.
     *
     * @param  method the action method.
     * @return        the presentation, derived when the method declares none.
     */
    static ActionPresentation read(final SourceMethod method) {

        final SourceAnnotation annotation = method.annotation(UI_ACTION_FQN).orElse(null);

        if (annotation == null) {

            return ActionPresentation.DERIVED;
        }

        return new ActionPresentation(annotation.stringValue(LABEL_ATTR).orElse(""),
            annotation.booleanValue(CONFIRM_ATTR).orElse(Boolean.FALSE),
            annotation.stringValue(FEATURE_FLAG_ATTR).orElse(""),
            annotation.booleanValue(RENDERED_ATTR).orElse(Boolean.TRUE));
    }
}

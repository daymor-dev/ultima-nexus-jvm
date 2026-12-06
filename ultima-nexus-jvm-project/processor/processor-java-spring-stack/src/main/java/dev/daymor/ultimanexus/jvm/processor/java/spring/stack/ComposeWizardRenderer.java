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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendStep;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

/**
 * Renders an entity's generated form as the ordered steps it declared.
 *
 * <p>
 * A wizard is presentation, not behaviour: the record is still assembled and
 * saved once, and every step reads and writes the same form state. That is why
 * the step machinery lives here rather than in the state holder — which page is
 * showing is the screen's business, and a hand-written replacement of the screen
 * should not inherit a field it has no use for.
 * </p>
 *
 * {@snippet :
 *
 * ComposeWizardRenderer renderer = new ComposeWizardRenderer(view);
 *
 * String inputs = renderer.inputs(fields -> renderInputs(fields));
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeScreenGenerator
 * @since  0.9.0
 */
final class ComposeWizardRenderer {

    /** The last-step-index placeholder the navigation and save templates carry. */
    private static final String LAST_INDEX_KEY = "{lastIndex}";

    /** The title placeholder a step heading carries. */
    private static final String TITLE_KEY = "{title}";

    /** The save control of a single-page form. */
    private static final String SAVE_TEMPLATE
        = """
                  // onDone runs from submit's success callback rather than beside it, so the screen
                  // only navigates away once the save landed — never off an invalid form or a failure.
                  Button(
                      enabled = !current.saving,
                      onClick = { state.submit { onDone() } },
                      modifier = Modifier.pointerCursor(!current.saving),
                  ) {
                      Text(text = uiText(UiText.SAVE))
                  }
          """;

    /** The save control of a multi-step form, offered only once every step is behind the user. */
    private static final String STEPPED_SAVE_TEMPLATE
        = """
                  if (step == {lastIndex}) {
                      // onDone runs from submit's success callback rather than beside it, so the
                      // screen only navigates away once the save landed — never off an invalid form.
                      Button(
                          enabled = !current.saving,
                          onClick = { state.submit { onDone() } },
                          modifier = Modifier.pointerCursor(!current.saving),
                      ) {
                          Text(text = uiText(UiText.SAVE))
                      }
                  }
          """;

    /** The Compose state imports only a multi-step form needs. */
    private static final String STEP_IMPORTS_TEMPLATE = """
                                                        import androidx.compose.runtime.mutableIntStateOf
                                                        import androidx.compose.runtime.remember
                                                        import androidx.compose.runtime.setValue
                                                        """;

    /** Remembers which page of a multi-step form is showing. */
    private static final String STEP_STATE_TEMPLATE = """
                                                              var step by remember { mutableIntStateOf(0) }

                                                      """;

    /** Opens the branch rendering one step's inputs. */
    private static final String STEP_OPEN_TEMPLATE = """
                                                             if (step == {index}) {
                                                     """;

    /** The heading a titled step shows above its inputs. */
    private static final String STEP_TITLE_TEMPLATE = """
                                                                  Text(text = "{title}")
                                                      """;

    /** Closes a step's branch. */
    private static final String STEP_CLOSE_TEMPLATE = """
                                                              }
                                                      """;

    /**
     * Moves between steps, and offers the save only on the last one.
     *
     * <p>
     * Save stays out of every earlier step deliberately: a form split into steps
     * reads as "finish these in order", and a save button beside step one invites
     * a half-filled record the backend then rejects.
     * </p>
     */
    private static final String STEP_NAVIGATION_TEMPLATE
        = """

                  Row {
                      if (step > 0) {
                          TextButton(onClick = { step-- }, modifier = Modifier.pointerCursor()) {
                              Text(text = uiText(UiText.BACK))
                          }
                      }
                      if (step < {lastIndex}) {
                          Button(onClick = { step++ }, modifier = Modifier.pointerCursor()) {
                              Text(text = uiText(UiText.NEXT))
                          }
                      }
                  }
          """;

    /** The entity's resolved frontend view surface. */
    private final FrontendViewModel view;

    /**
     * Creates a renderer for the entity's stepped form.
     *
     * @param view the entity's resolved frontend view surface.
     */
    ComposeWizardRenderer(final FrontendViewModel view) {

        this.view = Objects.requireNonNull(view, "view");
    }

    /**
     * Renders every step's inputs, each behind the branch that shows it.
     *
     * @param  renderInputs renders the inputs of one step's fields.
     * @return              the stepped form body.
     */
    String inputs(final Function<List<FrontendFieldModel>, String> renderInputs) {

        final StringBuilder source = new StringBuilder(720);
        source.append(STEP_STATE_TEMPLATE);
        final List<FrontendStep> steps = view.formSteps();

        for (int index = 0; index < steps.size(); index++) {

            final FrontendStep step = steps.get(index);
            source.append(STEP_OPEN_TEMPLATE.replace("{index}", Integer.toString(index)))
                .append(stepTitle(step))
                .append(indent(renderInputs.apply(fieldsOf(step))))
                .append(STEP_CLOSE_TEMPLATE);
        }
        return source + STEP_NAVIGATION_TEMPLATE.replace(LAST_INDEX_KEY, Integer.toString(steps.size() - 1));
    }

    private static String stepTitle(final FrontendStep step) {

        if (step.title().isEmpty()) {

            return "";
        }

        return STEP_TITLE_TEMPLATE.replace(TITLE_KEY, step.title());
    }

    private List<FrontendFieldModel> fieldsOf(final FrontendStep step) {

        final List<FrontendFieldModel> fields = new ArrayList<>(step.fields().size());

        for (final String name: step.fields()) {

            for (final FrontendFieldModel field: view.editableFields()) {

                if (field.name().equals(name)) {

                    fields.add(field);
                }
            }
        }
        return fields;
    }

    private static String indent(final String block) {

        final StringBuilder indented = new StringBuilder(block.length() + 64);

        for (final String line: block.split("\n", -1)) {

            if (line.isEmpty()) {

                indented.append('\n');
            } else {

                indented.append("    ").append(line).append('\n');
            }
        }
        return indented.substring(0, Math.max(0, indented.length() - 1));
    }

    /**
     * The Compose state imports a multi-step form needs.
     *
     * @return the imports, empty when the form is a single page.
     */
    String imports() {

        return GeneratedFragments.onlyIf(isStepped(), STEP_IMPORTS_TEMPLATE);
    }

    /**
     * Whether the entity split its form into steps.
     *
     * @return {@code true} when a wizard was declared.
     */
    boolean isStepped() {

        return !view.shape().steps().isEmpty();
    }

    /**
     * The save control, guarded by the last step when the form is stepped.
     *
     * @return the rendered save control.
     */
    String save() {

        if (isStepped()) {

            return STEPPED_SAVE_TEMPLATE.replace(LAST_INDEX_KEY, Integer.toString(view.formSteps().size() - 1))
                .stripTrailing();
        }

        return SAVE_TEMPLATE.stripTrailing();
    }
}

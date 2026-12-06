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
import java.util.Optional;
import java.util.stream.Collectors;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.i18n.TranslationTemplateWriter;
import dev.daymor.ultimanexus.jvm.processor.common.security.RestrictedWriteRules;

/**
 * What an entity's write-restricted fields change on its generated Compose form.
 *
 * <p>
 * The screens reach the server through the typed client, which refuses a
 * restricted field supplied without its role; what the form adds is the
 * affordance. A restricted input is drawn only for a viewer holding one of its
 * roles and its label is marked where a new record needs it, and a viewer who
 * could never complete a create is told which fields stand in the way instead
 * of being offered a save the server would refuse. The rules come from
 * {@link RestrictedWriteRules}, which the server-side surfaces share.
 * </p>
 *
 * {@snippet :
 *
 * ComposeRestrictedWrites restricted = new ComposeRestrictedWrites(metadata);
 *
 * String input = restricted.gate(field, inputSource); // wrapped in viewer.canPerform(...) when restricted
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ComposeRestrictedWrites {

    /** The label suffix marking a field a new record needs. */
    private static final String REQUIRED_SUFFIX = " + \" *\"";

    /** The placeholder a rendered role set is substituted for. */
    private static final String ROLES_KEY = "{roles}";

    /** The gate an input restricted to some roles is drawn under. */
    private static final String INPUT_GATE_OPEN = "        if (viewer.canPerform({roles})) {\n";

    /** Closes the gate an input is drawn under. */
    private static final String INPUT_GATE_CLOSE = "        }\n";

    /** The indentation added to the lines drawn under a gate. */
    private static final String NESTED = "    ";

    /** Lists the labels of the fields keeping this viewer from creating a record. */
    private static final String BLOCKERS_TEMPLATE
        = """
                  val restrictedCreateBlockers = listOfNotNull(
          {blockers}        )
                  if ({creating}restrictedCreateBlockers.isNotEmpty()) {
                      Text(
                          text = uiText(UiText.CREATE_RESTRICTED) + " " + restrictedCreateBlockers.joinToString(", "),
                          style = MaterialTheme.typography.bodyMedium,
                          color = MaterialTheme.colorScheme.error,
                      )
                  } else {
          {save}
                  }
          """;

    /** One blocker: the field's label, kept only when the viewer may not write it. */
    private static final String BLOCKER_TEMPLATE
        = "            uiText(\"{labelKey}\", \"{label}\").takeUnless { viewer.canPerform({roles}) },\n";

    /** The entity the form is generated for. */
    private final EntityMetadata metadata;

    /** The entity's write-restricted fields. */
    private final List<RestrictedWriteRules.Rule> rules;

    /**
     * Resolves the restricted fields of one entity.
     *
     * @param metadata the entity the form is generated for.
     */
    ComposeRestrictedWrites(final EntityMetadata metadata) {

        this.metadata = metadata;
        this.rules = RestrictedWriteRules.of(metadata);
    }

    /**
     * Returns whether the entity's form needs to know its viewer: an owned entity
     * offers a sharing choice, and an entity with restricted fields draws them
     * per viewer.
     *
     * @param  metadata the entity the form is generated for.
     * @return          {@code true} when the form declares a viewer.
     */
    static boolean formNeedsViewer(final EntityMetadata metadata) {

        return metadata.owned() || !RestrictedWriteRules.of(metadata).isEmpty();
    }

    /**
     * Draws a form input only for a viewer who may write its field.
     *
     * @param  field the form field.
     * @param  input the input's generated source.
     * @return       the source, wrapped in the viewer's role check when the
     *               field is write-restricted.
     */
    String gate(final FrontendFieldModel field, final String input) {

        final Optional<RestrictedWriteRules.Rule> rule = ruleOf(field.name());

        if (rule.isEmpty()) {

            return input;
        }
        final String nested = input.lines().map(line -> NESTED + line).collect(Collectors.joining("\n", "", "\n"));
        return INPUT_GATE_OPEN.replace(ROLES_KEY, rolesOf(rule.get())) + nested + INPUT_GATE_CLOSE;
    }

    /**
     * Returns what follows a field's label: a required marker for a restricted
     * field a new record needs, shown while the form creates one.
     *
     * @param  field    the form field.
     * @param  editable whether the form also edits records, so it can tell a
     *                  create from an edit.
     * @return          the Kotlin expression suffix, or empty.
     */
    String requiredMark(final FrontendFieldModel field, final boolean editable) {

        if (!ruleOf(field.name()).map(RestrictedWriteRules.Rule::requiredOnCreate).orElse(false)) {

            return "";
        }

        if (editable) {

            return " + if (id == null) \" *\" else \"\"";
        }
        return REQUIRED_SUFFIX;
    }

    /**
     * Replaces the form's save control, for a viewer some required field is
     * restricted from, with the reason no create is offered.
     *
     * @param  saveControl the save control's generated source.
     * @param  editable    whether the form also edits records; an edit is never
     *                     blocked, since a field it leaves out keeps its value.
     * @return             the save control, gated when a required field is
     *                     write-restricted.
     */
    String save(final String saveControl, final boolean editable) {

        final StringBuilder blockers = new StringBuilder(160);

        for (final RestrictedWriteRules.Rule rule: rules) {

            if (rule.requiredOnCreate()) {

                blockers.append(BLOCKER_TEMPLATE
                    .replace("{labelKey}",
                        TranslationTemplateWriter.fieldKey(metadata.entitySimpleName(), rule.field()))
                    .replace("{label}", FrontendViewModel.labelOf(rule.field()))
                    .replace(ROLES_KEY, rolesOf(rule)));
            }
        }

        if (blockers.isEmpty()) {

            return saveControl;
        }
        final String nestedSave = saveControl.lines().map(line -> NESTED + line).collect(Collectors.joining("\n"));
        return BLOCKERS_TEMPLATE.replace("{blockers}", blockers.toString())
            .replace("{creating}", GeneratedFragments.onlyIf(editable, "id == null && "))
            .replace("{save}", nestedSave)
            .stripTrailing();
    }

    private Optional<RestrictedWriteRules.Rule> ruleOf(final String field) {

        return rules.stream().filter(rule -> rule.field().equals(field)).findFirst();
    }

    private static String rolesOf(final RestrictedWriteRules.Rule rule) {

        return ComposeRoleGate.literal(rule.roles());
    }
}

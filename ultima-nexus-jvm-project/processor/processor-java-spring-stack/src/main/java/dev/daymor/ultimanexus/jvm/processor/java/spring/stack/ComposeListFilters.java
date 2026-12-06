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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.ListFacet;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.i18n.TranslationTemplateWriter;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinTypeNames;

/**
 * Emits the Kotlin behind a generated Compose list's filters: the selection a list is narrowed to, how the state
 * holder applies it, and the control the screen draws.
 *
 * <p>
 * An online list sends the selection to the server as the filter request's {@code IN} parameters, so it narrows the
 * rows the server returns rather than the page the device happens to hold. An offline list reads its rows from the
 * local store, so it matches them there — which is why an offline list filters only by values its rows carry: an
 * enum, or a to-one relationship's identifier.
 * </p>
 *
 * {@snippet :
 *
 * String filterClass = ComposeListFilters.filterClass("Ticket", view, "TicketResponse");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ComposeListFilters {

    /** The indentation of an argument of the online read. */
    private static final String ARGUMENT_INDENT = "                    ";

    /** The indentation of a facet in the screen's control. */
    private static final String FACET_INDENT = "                        ";

    /** Closes a Kotlin argument line. */
    private static final String ARGUMENT_END = ",\n";

    /** Wraps a selection so an empty one sends no parameter at all. */
    private static final String ABSENT_WHEN_EMPTY = ".ifEmpty { null }";

    /** Opens a Kotlin property declaration inside a class or composable body. */
    private static final String VAL = "    val ";

    /** The entity placeholder in the intent templates. */
    private static final String ENTITY_KEY = "{entity}";

    /** The initial capacity of a generated filter class. */
    private static final int FILTER_CLASS_CAPACITY = 640;

    /** The initial capacity of the generated filter control. */
    private static final int CONTROL_CAPACITY = 480;

    /** The initial capacity of the generated online read. */
    private static final int READ_CAPACITY = 160;

    /** The initial capacity of the generated option loads. */
    private static final int OPTIONS_CAPACITY = 160;

    private ComposeListFilters() {

        // Not instantiable
    }

    /**
     * Whether the list offers any filter.
     *
     * @param  view the frontend view.
     * @return      {@code true} when the list declared at least one servable filter.
     */
    static boolean applies(final FrontendViewModel view) {

        return !view.facets().isEmpty();
    }

    /**
     * The fields whose choices are another entity's rows, loaded by the state holder: every picker of the form, and
     * every relationship the list filters by.
     *
     * @param  view the frontend view.
     * @return      the fields, each once, pickers first.
     */
    static List<FrontendFieldModel> optionFields(final FrontendViewModel view) {

        final Map<String, FrontendFieldModel> fields = new LinkedHashMap<>();

        for (final FrontendFieldModel field: ComposePickers.pickerFields(view.editableFields())) {

            fields.put(field.name(), field);
        }

        for (final ListFacet facet: view.facets()) {

            if (facet.related()) {

                fields.putIfAbsent(facet.field().name(), facet.field());
            }
        }
        return List.copyOf(fields.values());
    }

    /**
     * The data class holding what the list is narrowed to.
     *
     * @param  entity the entity's simple name.
     * @param  view   the frontend view.
     * @param  model  the Kotlin row type, matched against when the list is offline.
     * @return        the class, or an empty string when the list offers no filter.
     */
    static String filterClass(final String entity, final FrontendViewModel view, final String model) {

        if (!applies(view)) {

            return "";
        }
        final StringBuilder source = new StringBuilder(FILTER_CLASS_CAPACITY).append("/** What the `")
            .append(entity)
            .append("` list is narrowed to: a row matches any of the values chosen in a filter, and every filter at"
                + " once. */\npublic data class ")
            .append(entity)
            .append("ListFilter(\n");
        final List<String> sizes = new ArrayList<>();
        final List<String> toggles = new ArrayList<>();
        final List<String> matches = new ArrayList<>();

        for (final ListFacet facet: view.facets()) {

            final String name = facet.field().name();
            source.append(VAL).append(name).append(": Set<String> = emptySet(),\n");
            sizes.add(name + ".size");
            toggles.add("        \""
                + name
                + "\" -> copy("
                + name
                + " = if (value in "
                + name
                + ") "
                + name
                + " - value else "
                + name
                + " + value)\n");
            matches.add("(" + name + ".isEmpty() || row." + name + "?." + rowKey(facet) + " in " + name + ")");
        }
        source.append(
            ") {\n\n    /** How many values are chosen, across every filter. */\n    public val count: Int get() = ")
            .append(String.join(" + ", sizes))
            .append("\n\n    /** This selection with the value chosen, or removed when it already was. */\n"
                + "    public fun toggled(facet: String, value: String): ")
            .append(entity)
            .append("ListFilter = when (facet) {\n")
            .append(String.join("", toggles))
            .append("        else -> this\n    }\n");

        if (view.offline()) {

            source
                .append("\n    /** Whether a row the device holds is one the list shows. */\n"
                    + "    public fun matches(row: ")
                .append(model)
                .append("): Boolean =\n        ")
                .append(String.join(" &&\n            ", matches))
                .append('\n');
        }
        return source.append("}\n\n").toString();
    }

    /**
     * The selection's place in the screen state.
     *
     * @param  entity the entity's simple name.
     * @param  view   the frontend view.
     * @return        the property, or an empty string when the list offers no filter.
     */
    static String uiStateProperty(final String entity, final FrontendViewModel view) {

        if (!applies(view)) {

            return "";
        }
        return "    val filter: " + entity + "ListFilter = " + entity + "ListFilter(),\n";
    }

    /**
     * The online read, sending the selection as the filter request's parameters.
     *
     * @param  view the frontend view.
     * @return      the Kotlin call.
     */
    static String onlineRead(final FrontendViewModel view) {

        if (!applies(view)) {

            return "client.findAll()";
        }
        final StringBuilder call = new StringBuilder(READ_CAPACITY).append("client.findAll(\n");

        for (final ListFacet facet: view.facets()) {

            call.append(ARGUMENT_INDENT)
                .append(facet.parameter())
                .append(" = ")
                .append(argument(facet))
                .append(ARGUMENT_END);
        }
        return call.append("                )").toString();
    }

    /**
     * The intents choosing and clearing filter values.
     *
     * @param  entity the entity's simple name.
     * @param  view   the frontend view.
     * @return        the functions, or an empty string when the list offers no filter.
     */
    static String intents(final String entity, final FrontendViewModel view) {

        if (!applies(view)) {

            return "";
        }

        if (view.offline()) {

            return """

                       public fun toggleFilter(facet: String, value: String) {
                           mutableState.update { current ->
                               val filter = current.filter.toggled(facet, value)
                               current.copy(filter = filter, items = allRows.filter(filter::matches))
                           }
                       }

                       public fun clearFilter() {
                           mutableState.update { it.copy(filter = {entity}ListFilter(), items = allRows) }
                       }
                   """.replace(ENTITY_KEY, entity);
        }
        return """

                   public fun toggleFilter(facet: String, value: String) {
                       mutableState.update { it.copy(filter = it.filter.toggled(facet, value)) }
                       refresh()
                   }

                   public fun clearFilter() {
                       mutableState.update { it.copy(filter = {entity}ListFilter()) }
                       refresh()
                   }
               """.replace(ENTITY_KEY, entity);
    }

    /**
     * How an offline holder applies the rows the store emits: kept whole, and shown through the selection.
     *
     * @param  view the frontend view.
     * @return      the Kotlin statements.
     */
    static String offlineRows(final FrontendViewModel view) {

        if (!applies(view)) {

            return "mutableState.update { it.copy(items = rows) }";
        }
        return "allRows = rows\n"
            + "                        mutableState.update { it.copy(items = rows.filter(it.filter::matches)) }";
    }

    /**
     * The offline holder's copy of every stored row, which a changed selection is matched against again.
     *
     * @param  view  the frontend view.
     * @param  model the Kotlin row type.
     * @return       the property, or an empty string when the list offers no filter.
     */
    static String offlineRowsProperty(final FrontendViewModel view, final String model) {

        if (!applies(view) || !view.offline()) {

            return "";
        }
        return "\n    private var allRows: List<" + model + "> = emptyList()\n";
    }

    /**
     * The list screen's option loads for the relationships it filters by.
     *
     * @param  view the frontend view.
     * @return      the Kotlin statements.
     */
    static String screenOptions(final FrontendViewModel view) {

        final StringBuilder lines = new StringBuilder(OPTIONS_CAPACITY);

        for (final ListFacet facet: view.facets()) {

            if (facet.related()) {

                final String name = facet.field().name();
                lines.append(VAL)
                    .append(name)
                    .append("Options by state.")
                    .append(name)
                    .append("Options.collectAsState()\n    LaunchedEffect(state) { state.load")
                    .append(NamingConventions.capitalize(name))
                    .append("Options() }\n");
            }
        }
        return lines.toString();
    }

    /**
     * The filter control the list screen draws above its rows.
     *
     * @param  entity the entity's simple name.
     * @param  view   the frontend view.
     * @return        the Kotlin, or an empty string when the list offers no filter.
     */
    static String screenControl(final String entity, final FrontendViewModel view) {

        if (!applies(view)) {

            return "";
        }
        final StringBuilder control = new StringBuilder(CONTROL_CAPACITY).append("            ")
            .append(ComposeStateGenerator.RUNTIME_PACKAGE)
            .append(".ListFilters(\n                facets = listOf(\n");

        for (final ListFacet facet: view.facets()) {

            final String name = facet.field().name();
            control.append(ARGUMENT_INDENT)
                .append(ComposeStateGenerator.RUNTIME_PACKAGE)
                .append(".FilterFacet(\n")
                .append(FACET_INDENT)
                .append("key = \"")
                .append(name)
                .append("\",\n")
                .append(FACET_INDENT)
                .append("label = uiText(\"")
                .append(TranslationTemplateWriter.fieldKey(entity, name))
                .append("\", \"")
                .append(facet.field().label())
                .append("\"),\n")
                .append(FACET_INDENT)
                .append("options = ")
                .append(options(facet))
                .append(ARGUMENT_END)
                .append(FACET_INDENT)
                .append("selected = current.filter.")
                .append(name)
                .append(ARGUMENT_END);

            if (facet.related()) {

                control.append(FACET_INDENT).append("load = ").append(name).append("Options.load,\n");
            }
            control.append("                    ),\n");
        }
        return control.append("""
                                              ),
                                              resultCount = current.items.size,
                                              onToggle = state::toggleFilter,
                                              onClear = state::clearFilter,
                                              modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                          )
                              """).toString();
    }

    private static String options(final ListFacet facet) {

        if (facet.related()) {

            return facet.field().name() + "Options.options";
        }
        return "enumValues<"
            + KotlinTypeNames.render(facet.valueType())
            + ">().map { "
            + ComposeStateGenerator.RUNTIME_PACKAGE
            + ".PickerOption(it.name, it.name) }";
    }

    private static String argument(final ListFacet facet) {

        final String selection = "mutableState.value.filter." + facet.field().name();

        if (facet.kind() == ListFacet.Kind.ENUM) {

            return selection
                + ".mapNotNull { name -> enumValues<"
                + KotlinTypeNames.render(facet.valueType())
                + ">().firstOrNull { it.name == name } }"
                + ABSENT_WHEN_EMPTY;
        }
        return selection + ".toList()" + ABSENT_WHEN_EMPTY;
    }

    private static String rowKey(final ListFacet facet) {

        if (facet.kind() == ListFacet.Kind.ENUM) {

            return "name";
        }
        return "id";
    }
}

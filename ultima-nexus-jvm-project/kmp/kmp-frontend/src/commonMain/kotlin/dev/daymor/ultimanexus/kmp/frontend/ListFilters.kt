/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.kmp.frontend

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * How many choices a filter offers before the sheet adds a search box: past this, scanning the chips is the slower way
 * to find one.
 */
public const val FILTER_SEARCH_THRESHOLD: Int = 8

/**
 * One filter a generated list offers: a field the list is narrowed by, with the values a person may choose.
 *
 * Immutable rather than a data class, for the reason [PickerOptions] is: a collection component makes Compose treat the
 * type as unstable. Both collections are copied, so the promise holds.
 *
 * ```kotlin
 * FilterFacet(key = "severity", label = "Severity", options = severities, selected = state.filter.severity)
 * ```
 *
 * @property key identifies the filter to [ListFilters]'s callbacks.
 * @property label heads the filter's section of the sheet.
 * @property load where loading the choices stands, for a filter whose choices are another entity's rows.
 * @author Malcolm Rozé
 * @since 0.9.0
 */
@Immutable
public class FilterFacet(
    public val key: String,
    public val label: String,
    options: List<PickerOption>,
    selected: Set<String>,
    public val load: LoadState = LoadState.Idle,
) {

    /** The values a person may choose, in the order shown. */
    public val options: List<PickerOption> = options.toList()

    /** The identifiers of the chosen values. */
    public val selected: Set<String> = selected.toSet()

    override fun equals(other: Any?): Boolean {

        if (this === other) {
            return true
        }
        return other is FilterFacet &&
            key == other.key &&
            label == other.label &&
            options == other.options &&
            selected == other.selected &&
            load == other.load
    }

    override fun hashCode(): Int = listOf(key, label, options, selected, load).hashCode()

    override fun toString(): String = "FilterFacet(key=$key, selected=$selected)"
}

/**
 * The filter control of a generated list: a button counting the active filters, the chosen values as removable chips
 * above the results, and a bottom sheet holding every choice.
 *
 * Each part answers a way a filter surface goes wrong. The count sits on the button because it is the one thing left on
 * screen once the sheet closes — without it a list narrowed to three rows reads as a list of three rows. The chosen
 * values sit above the results, wrapping rather than scrolling, so what is filtering is always visible. The sheet
 * states that a filter matches any of its chosen values, since two chosen values mean "either" or "both" and a person
 * who guesses wrong blames the list. A search box appears once a filter offers more than [FILTER_SEARCH_THRESHOLD]
 * choices, "Clear all" only when there is something to clear, and the sheet is dismissed by a button naming how many
 * rows the selection leaves, so a selection that leaves none is seen before the sheet closes.
 *
 * ```kotlin
 * ListFilters(
 *     facets = listOf(FilterFacet("severity", "Severity", severities, state.filter.severity)),
 *     resultCount = state.items.size,
 *     onToggle = screenState::toggleFilter,
 *     onClear = screenState::clearFilter,
 * )
 * ```
 *
 * @param facets the filters the list offers.
 * @param resultCount how many rows the current selection leaves.
 * @param onToggle chooses a value, or removes it when already chosen: the filter's key, then the value's identifier.
 * @param onClear removes every chosen value.
 * @param modifier applied to the bar above the results.
 * @author Malcolm Rozé
 * @since 0.9.0
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
public fun ListFilters(
    facets: List<FilterFacet>,
    resultCount: Int,
    onToggle: (String, String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val active = facets.sumOf { facet -> facet.selected.size }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.pointerCursor()) {
            Text(text = filtersLabel(active))
        }

        if (active > 0) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                facets.forEach { facet ->
                    facet.selected.forEach { id ->
                        val label = facet.options.firstOrNull { option -> option.id == id }?.label ?: id
                        InputChip(
                            selected = true,
                            onClick = { onToggle(facet.key, id) },
                            label = { Text(text = label) },
                            trailingIcon = {
                                Icon(
                                    imageVector = UiIcons.Close,
                                    contentDescription = uiText(UiText.FILTER_REMOVE).replace(PLACEHOLDER, label),
                                )
                            },
                            modifier = Modifier.pointerCursor(),
                        )
                    }
                }
                TextButton(onClick = onClear, modifier = Modifier.pointerCursor()) {
                    Text(text = uiText(UiText.FILTER_CLEAR_ALL))
                }
            }
        }
    }

    if (open) {
        ModalBottomSheet(onDismissRequest = { open = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(text = uiText(UiText.FILTER_ANY), style = MaterialTheme.typography.bodyMedium)
                facets.forEach { facet -> FacetSection(facet = facet, onToggle = onToggle) }
                if (active > 0) {
                    TextButton(onClick = onClear, modifier = Modifier.pointerCursor()) {
                        Text(text = uiText(UiText.FILTER_CLEAR_ALL))
                    }
                }
                Button(
                    onClick = { open = false },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).pointerCursor(),
                ) {
                    Text(text = uiText(UiText.FILTER_SHOW_RESULTS).replace(PLACEHOLDER, resultCount.toString()))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FacetSection(facet: FilterFacet, onToggle: (String, String) -> Unit) {
    var query by rememberSaveable(facet.key) { mutableStateOf("") }
    val shown =
        if (query.isBlank()) facet.options
        else facet.options.filter { option -> option.label.contains(query.trim(), ignoreCase = true) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = facet.label, style = MaterialTheme.typography.titleSmall)
        if (facet.options.size > FILTER_SEARCH_THRESHOLD) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(text = uiText(UiText.FILTER_SEARCH)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (facet.load is LoadState.Loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        (facet.load as? LoadState.Failed)?.let { failure ->
            Text(
                text = failure.message(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            shown.forEach { option ->
                FilterChoiceChip(
                    selected = option.id in facet.selected,
                    onClick = { onToggle(facet.key, option.id) },
                    label = option.label,
                )
            }
        }
    }
}

@Composable
private fun filtersLabel(active: Int): String =
    if (active == 0) uiText(UiText.FILTERS) else uiText(UiText.FILTERS_ACTIVE).replace(PLACEHOLDER, active.toString())

/** The placeholder a filter word carries its number or name in. */
private const val PLACEHOLDER = "{0}"

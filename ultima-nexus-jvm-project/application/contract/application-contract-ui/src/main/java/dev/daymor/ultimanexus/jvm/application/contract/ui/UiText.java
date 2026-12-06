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

/**
 * The words every generated screen shows.
 *
 * <p>
 * A closed set, for the same reason {@link UiFailure} is one: a word that exists
 * only as a literal inside a template or a view cannot be translated without
 * editing the framework. Naming each one gives it a stable key, and a key is all a
 * translation needs.
 * </p>
 *
 * <p>
 * This is the CRUD chrome an application sees whatever it generates — buttons,
 * column headings, empty states. The operational pages keep their own vocabulary in
 * {@link UiOpsText}; both share one key namespace through {@link UiWord}.
 * </p>
 *
 * <p>
 * An application's OWN words are deliberately absent: entity names and field labels
 * come from the annotations and are keyed by {@link UiEntityText}, so a consumer
 * translates its domain without colliding with the framework's.
 * </p>
 *
 * {@snippet :
 *
 * final String label = resolver.resolve(UiText.SAVE);
 * }
 *
 * @author Malcolm Rozé
 * @see    UiWord
 * @since  0.9.0
 */
// One constant per word every generated screen shows: the count is the size of the vocabulary, not a design smell.
@SuppressWarnings("PMD.ExcessivePublicCount")
public enum UiText implements UiWord {

    /** Confirms a form. */
    SAVE("Save"),

    /** Abandons a form. */
    CANCEL("Cancel"),

    /** Confirms a destructive action. */
    CONFIRM("Confirm"),

    /** Opens the editor for an existing record. */
    EDIT("Edit"),

    /** Removes a record. */
    DELETE("Delete"),

    /** Warns that a destructive action is final. */
    DELETE_WARNING("This cannot be undone."),

    /** Starts a new record. */
    NEW("New"),

    /** Opens a record. */
    VIEW("View"),

    /** Returns to the previous screen. */
    BACK("Back"),

    /** Repeats a request that failed. */
    TRY_AGAIN("Try again"),

    /** Downloads the current data. */
    DOWNLOAD("Download"),

    /** Exports the current data. */
    EXPORT("Export"),

    /** Returns to the landing screen. */
    HOME("Home"),

    /** The landing screen's greeting. */
    WELCOME("Welcome"),

    /** What a list says instead of showing headings above nothing. */
    EMPTY("Nothing here yet."),

    /** The heading above a failure. */
    FAILURE_HEADING("Something went wrong"),

    /** The column holding a row's controls. */
    ACTIONS("Actions"),

    /** A record's own name. */
    TITLE("Title"),

    /** A record's explanatory text. */
    DESCRIPTION("Description"),

    /** A record's current state. */
    STATUS("Status"),

    /** One record. */
    RECORD("Record"),

    /** A record's detail screen. */
    DETAIL("Detail"),

    /** The records an entity holds. */
    ENTITIES("Entities"),

    /** Links between records. */
    RELATIONSHIPS("Relationships"),

    /** Attaches a related record. */
    LINK("Link"),

    /** Detaches a related record. */
    UNLINK("Unlink"),

    /** Attaches something to a record, such as a file. */
    ADD("Add"),

    /** Takes an attached thing away again. */
    REMOVE("Remove"),

    /** Moves to the following step of a multi-step form. */
    NEXT("Next"),

    /** Heads the section listing a record's stored files. */
    ATTACHMENTS("Attachments"),

    /** Confirms that a file was added to a record. */
    FILE_ADDED("File added"),

    /** Moves a row of an ordered list one place towards the start. */
    MOVE_UP("Move up"),

    /** Moves a row of an ordered list one place towards the end. */
    MOVE_DOWN("Move down"),

    /** Confirms that an ordered list of children was stored. */
    CHILDREN_SAVED("Saved"),

    /** Starts playback of an attached audio or video file. */
    PLAY("Play"),

    /**
     * Says the running platform offers no way to choose a file.
     *
     * <p>
     * Shown in place of the attach control rather than instead of nothing: a screen
     * that simply hides the control still states that a file is wanted, so it asks
     * for something it will not let anybody supply. Saying so out loud is also what
     * reaches a screen reader, which a hidden button does not.
     * </p>
     */
    ATTACHMENTS_UNSUPPORTED("Adding a file is not supported here."),

    /** Heads the choice of who a row of an owned entity is for. */
    SHARING("Shared with"),

    /** The sharing choice keeping a row to the person writing it. */
    SHARING_PRIVATE("Just me"),

    /** The sharing choice making a row shared rather than owned by anyone. */
    SHARING_EVERYONE("Everyone"),

    /** Opens the filters of a list that has none chosen. */
    FILTERS("Filters"),

    /**
     * Opens the filters of a list, counting the chosen values: the one sign left on screen that the list is narrowed.
     */
    FILTERS_ACTIVE("Filters ({0})"),

    /** States how chosen values combine, since two chosen values could mean either or both. */
    FILTER_ANY("A row is shown when it matches any of the values chosen in a filter, and every filter at once."),

    /** Removes every chosen filter value. */
    FILTER_CLEAR_ALL("Clear all"),

    /** Narrows a long list of filter values to those matching what is typed. */
    FILTER_SEARCH("Search"),

    /** Closes the filters, naming how many rows the selection leaves. */
    FILTER_SHOW_RESULTS("Show {0} results"),

    /** Names the action removing one chosen filter value, for a screen reader. */
    FILTER_REMOVE("Remove {0}");

    /** The word shown when nothing is translated. */
    private final String defaultText;

    UiText(final String word) {

        this.defaultText = word;
    }

    @Override
    public String text() {

        return defaultText;
    }
}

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

import dev.daymor.ultimanexus.kmp.client.KmpTextResolver

/**
 * Every word the generated Compose screens put in front of a person.
 *
 * The multiplatform peer of the server-rendered frontend's own catalogue, and deliberately keyed identically: an
 * application that translates `ultima-nexus.ui.save` gets the word on its web page and in its app from one entry, and
 * the two cannot drift into saying different things.
 *
 * Keys are literal rather than derived from `name`, because R8 rewrites enum names in an Android release build — a key
 * built from the name would match the bundle in debug and silently stop matching in the build that ships.
 */
public enum class UiText(
    /** The word shown when nothing is translated. */
    override val text: String,
    /** The bundle key a translation is looked up under. */
    override val messageKey: String,
) : UiWord {

    /** Confirms a form. */
    SAVE("Save", "ultima-nexus.ui.save"),

    /** Abandons a form. */
    CANCEL("Cancel", "ultima-nexus.ui.cancel"),

    /** Opens the editor for an existing record. */
    EDIT("Edit", "ultima-nexus.ui.edit"),

    /** Removes a record. */
    DELETE("Delete", "ultima-nexus.ui.delete"),

    /** Starts a new record. */
    NEW("New", "ultima-nexus.ui.new"),

    /** Returns to the previous screen. */
    BACK("Back", "ultima-nexus.ui.back"),

    /** Repeats a request that failed. */
    TRY_AGAIN("Try again", "ultima-nexus.ui.try.again"),

    /** What a list says instead of showing nothing. */
    EMPTY("Nothing here yet.", "ultima-nexus.ui.empty"),

    /** Attaches something to a record, such as a file. */
    ADD("Add", "ultima-nexus.ui.add"),

    /** Takes an attached thing away again. */
    REMOVE("Remove", "ultima-nexus.ui.remove"),

    /** Moves a row of an ordered list one place towards the start. */
    MOVE_UP("Move up", "ultima-nexus.ui.move.up"),

    /** Moves a row of an ordered list one place towards the end. */
    MOVE_DOWN("Move down", "ultima-nexus.ui.move.down"),

    /** Confirms that an ordered list of children was stored. */
    CHILDREN_SAVED("Saved", "ultima-nexus.ui.children.saved"),

    /** Moves to the following step of a multi-step form. */
    NEXT("Next", "ultima-nexus.ui.next"),

    /** Confirms a destructive action. */
    CONFIRM("Confirm", "ultima-nexus.ui.confirm"),

    /** Warns that a destructive action cannot be reversed. */
    DELETE_WARNING("This cannot be undone.", "ultima-nexus.ui.delete.warning"),

    /** Opens a record without editing it. */
    VIEW("View", "ultima-nexus.ui.view"),

    /** Fetches an attached file onto the device. */
    DOWNLOAD("Download", "ultima-nexus.ui.download"),

    /** Writes the visible records out to a file. */
    EXPORT("Export", "ultima-nexus.ui.export"),

    /** Names the application's starting screen. */
    HOME("Home", "ultima-nexus.ui.home"),

    /** Greets a person on the starting screen. */
    WELCOME("Welcome", "ultima-nexus.ui.welcome"),

    /** Heads the panel shown when a request failed. */
    FAILURE_HEADING("Something went wrong", "ultima-nexus.ui.failure.heading"),

    /** Heads the column or row holding a record's actions. */
    ACTIONS("Actions", "ultima-nexus.ui.actions"),

    /** Labels a record's principal text. */
    TITLE("Title", "ultima-nexus.ui.title"),

    /** Labels a record's longer text. */
    DESCRIPTION("Description", "ultima-nexus.ui.description"),

    /** Labels a record's current state. */
    STATUS("Status", "ultima-nexus.ui.status"),

    /** Names one stored row. */
    RECORD("Record", "ultima-nexus.ui.record"),

    /** Names the screen showing one record in full. */
    DETAIL("Detail", "ultima-nexus.ui.detail"),

    /** Names the set of record kinds an application holds. */
    ENTITIES("Entities", "ultima-nexus.ui.entities"),

    /** Heads the section listing a record's relationships. */
    RELATIONSHIPS("Relationships", "ultima-nexus.ui.relationships"),

    /** Joins two records. */
    LINK("Link", "ultima-nexus.ui.link"),

    /** Separates two joined records. */
    UNLINK("Unlink", "ultima-nexus.ui.unlink"),

    /** Heads the section listing a record's stored files. */
    ATTACHMENTS("Attachments", "ultima-nexus.ui.attachments"),

    /** Starts playback of an attached audio or video file. */
    PLAY("Play", "ultima-nexus.ui.play"),

    /**
     * Says the running platform offers no way to choose a file.
     *
     * Shown in place of the attach control rather than instead of nothing: a screen that simply hides the control still
     * states that a file is wanted, so it asks for something it will not let anybody supply. Saying so out loud is also
     * what reaches a screen reader, which a hidden button does not.
     */
    ATTACHMENTS_UNSUPPORTED("Adding a file is not supported here.", "ultima-nexus.ui.attachments.unsupported"),

    /** Heads the section showing a record's picture. */
    IMAGE("Image", "ultima-nexus.ui.image"),

    /** Starts choosing a picture for a record. */
    CHOOSE_IMAGE("Choose image", "ultima-nexus.ui.choose.image"),

    /** Heads the dialog in which a chosen picture is framed before it is sent. */
    CROP_IMAGE("Crop the image", "ultima-nexus.ui.crop.image"),

    /** Explains how the crop control is operated, by pointer and by keyboard. */
    CROP_HINT(
        "Drag the frame or its corners to choose what is kept; pinch or double-tap to zoom. With a keyboard, the " +
            "arrow keys move the frame; Shift with an arrow moves that edge outward, and Alt inward.",
        "ultima-nexus.ui.crop.hint",
    ),

    /** Names the crop frame for a screen reader, which cannot see what it frames. */
    CROP_AREA("Crop area", "ultima-nexus.ui.crop.area"),

    /**
     * Says where the crop frame is, for a screen reader: its width, height, and distance from the left and top, each a
     * whole percentage of the picture area.
     */
    CROP_POSITION("{0}% wide and {1}% tall, {2}% from the left and {3}% from the top", "ultima-nexus.ui.crop.position"),

    /** Says the crop frame has not been placed yet, while the picture is still being opened. */
    CROP_NOT_PLACED("Not yet placed", "ultima-nexus.ui.crop.not.placed"),

    /** Moves the whole crop frame left, from a screen reader's actions. */
    CROP_MOVE_LEFT("Move the crop area left", "ultima-nexus.ui.crop.move.left"),

    /** Moves the whole crop frame up, from a screen reader's actions. */
    CROP_MOVE_UP("Move the crop area up", "ultima-nexus.ui.crop.move.up"),

    /** Moves the whole crop frame right, from a screen reader's actions. */
    CROP_MOVE_RIGHT("Move the crop area right", "ultima-nexus.ui.crop.move.right"),

    /** Moves the whole crop frame down, from a screen reader's actions. */
    CROP_MOVE_DOWN("Move the crop area down", "ultima-nexus.ui.crop.move.down"),

    /** Widens the crop frame on its left, from a screen reader's actions. */
    CROP_GROW_LEFT("Move the left edge outward", "ultima-nexus.ui.crop.grow.left"),

    /** Narrows the crop frame on its left, from a screen reader's actions. */
    CROP_SHRINK_LEFT("Move the left edge inward", "ultima-nexus.ui.crop.shrink.left"),

    /** Heightens the crop frame at its top, from a screen reader's actions. */
    CROP_GROW_TOP("Move the top edge outward", "ultima-nexus.ui.crop.grow.top"),

    /** Lowers the crop frame's top, from a screen reader's actions. */
    CROP_SHRINK_TOP("Move the top edge inward", "ultima-nexus.ui.crop.shrink.top"),

    /** Widens the crop frame on its right, from a screen reader's actions. */
    CROP_GROW_RIGHT("Move the right edge outward", "ultima-nexus.ui.crop.grow.right"),

    /** Narrows the crop frame on its right, from a screen reader's actions. */
    CROP_SHRINK_RIGHT("Move the right edge inward", "ultima-nexus.ui.crop.shrink.right"),

    /** Heightens the crop frame at its bottom, from a screen reader's actions. */
    CROP_GROW_BOTTOM("Move the bottom edge outward", "ultima-nexus.ui.crop.grow.bottom"),

    /** Raises the crop frame's bottom, from a screen reader's actions. */
    CROP_SHRINK_BOTTOM("Move the bottom edge inward", "ultima-nexus.ui.crop.shrink.bottom"),

    /** Names the choice of shape the crop keeps. */
    CROP_SHAPE("Shape", "ultima-nexus.ui.crop.shape"),

    /** The shape choice letting the frame take any proportions. */
    CROP_FREE("Free", "ultima-nexus.ui.crop.free"),

    /** Turns the picture a quarter turn counter-clockwise. */
    ROTATE_LEFT("Rotate left", "ultima-nexus.ui.rotate.left"),

    /** Turns the picture a quarter turn clockwise. */
    ROTATE_RIGHT("Rotate right", "ultima-nexus.ui.rotate.right"),

    /** Names the slider turning the picture by a few degrees, to level a tilted horizon. */
    STRAIGHTEN("Straighten", "ultima-nexus.ui.straighten"),

    /** Puts the frame, the zoom and the rotation back where the crop opened. */
    CROP_RESET("Reset the crop", "ultima-nexus.ui.crop.reset"),

    /** Says the confirmed crop could not be produced, so nothing was sent. */
    CROP_FAILED("The crop could not be made. Try again or choose another image.", "ultima-nexus.ui.crop.failed"),

    /** Confirms the framed picture as the one to send. */
    USE_CROP("Use this crop", "ultima-nexus.ui.use.crop"),

    /**
     * Says a chosen picture cannot be shown on this device, so it cannot be framed here and is sent as chosen — the
     * server then keeps its centre.
     */
    IMAGE_NOT_PREVIEWABLE(
        "This image cannot be shown on this device. It is sent as it is, and its centre is kept.",
        "ultima-nexus.ui.image.not.previewable",
    ),

    /** Says a chosen file is not one of the image types the record accepts. */
    IMAGE_NOT_ACCEPTED("That file is not an image this record accepts.", "ultima-nexus.ui.image.not.accepted"),

    /**
     * Says the running application offers no way to decode images, so pictures are drawn as placeholders.
     *
     * Shown rather than a silent placeholder, for the reason [ATTACHMENTS_UNSUPPORTED] is: a screen that draws an empty
     * frame where a picture belongs reads as a record without one.
     */
    IMAGES_UNSUPPORTED("Images cannot be shown here.", "ultima-nexus.ui.images.unsupported"),

    /** Names the language choice. */
    LANGUAGE("Language", "ultima-nexus.ui.language"),

    /** Names the light/dark appearance choice. */
    APPEARANCE("Appearance", "ultima-nexus.ui.appearance"),

    /** The appearance choice that follows the device's own setting. */
    APPEARANCE_SYSTEM("System", "ultima-nexus.ui.appearance.system"),

    /** The appearance choice that is always light. */
    APPEARANCE_LIGHT("Light", "ultima-nexus.ui.appearance.light"),

    /** The appearance choice that is always dark. */
    APPEARANCE_DARK("Dark", "ultima-nexus.ui.appearance.dark"),

    /** Announces the appearance entry currently in use, which colour alone does not convey. */
    APPEARANCE_SELECTED("Selected", "ultima-nexus.ui.appearance.selected"),

    /** Announces an appearance entry that is not in use. */
    APPEARANCE_NOT_SELECTED("Not selected", "ultima-nexus.ui.appearance.not.selected"),

    /** Names the link that moves keyboard focus past the bars to the screen's content. */
    SKIP_TO_CONTENT("Skip to content", "ultima-nexus.ui.skip.to.content"),

    /** Heads the choice of who a new row of an owned entity belongs to. */
    SHARING("Shared with", "ultima-nexus.ui.sharing"),

    /** The sharing choice keeping a row to the person creating it. */
    SHARING_PRIVATE("Just me", "ultima-nexus.ui.sharing.private"),

    /** The sharing choice making a row shared rather than owned by anyone. */
    SHARING_EVERYONE("Everyone", "ultima-nexus.ui.sharing.everyone"),

    /** Opens the filters of a list that has none chosen. */
    FILTERS("Filters", "ultima-nexus.ui.filters"),

    /**
     * Opens the filters of a list, counting the chosen values: the one sign left on screen that the list is narrowed.
     */
    FILTERS_ACTIVE("Filters ({0})", "ultima-nexus.ui.filters.active"),

    /** States how chosen values combine, since two chosen values could mean either or both. */
    FILTER_ANY(
        "A row is shown when it matches any of the values chosen in a filter, and every filter at once.",
        "ultima-nexus.ui.filter.any",
    ),

    /** Removes every chosen filter value. */
    FILTER_CLEAR_ALL("Clear all", "ultima-nexus.ui.filter.clear.all"),

    /** Narrows a long list of filter values to those matching what is typed. */
    FILTER_SEARCH("Search", "ultima-nexus.ui.filter.search"),

    /** Closes the filters, naming how many rows the selection leaves. */
    FILTER_SHOW_RESULTS("Show {0} results", "ultima-nexus.ui.filter.show.results"),

    /** Names the action removing one chosen filter value, for a screen reader. */
    FILTER_REMOVE("Remove {0}", "ultima-nexus.ui.filter.remove"),

    /** Says a mandatory field has been left empty. */
    INVALID_REQUIRED("This field is required.", "ultima-nexus.ui.invalid.required"),

    /** Says the viewer holds none of the roles a field they filled in may be written by. */
    FIELD_RESTRICTED("You are not allowed to fill in this field.", "ultima-nexus.ui.field.restricted"),

    /** Says what was typed is the hidden value the viewer is shown for a field, not a real one. */
    FIELD_MASKED(
        "This is the hidden value you are shown, not a real one. Enter the real value or leave the field empty.",
        "ultima-nexus.ui.field.masked",
    ),

    /**
     * Says why a form offers no way to create a record: a field every new record needs can only be filled in by someone
     * holding a role the viewer lacks. The fields' labels follow it.
     */
    CREATE_RESTRICTED(
        "You cannot create this record. Only someone with more access can fill in:",
        "ultima-nexus.ui.create.restricted",
    ),

    /** Says what was typed into a numeric field does not parse. */
    INVALID_NUMBER("Enter a number.", "ultima-nexus.ui.invalid.number"),

    /** Says what was typed matches none of a field's permitted values. */
    INVALID_CHOICE("Choose one of the available options.", "ultima-nexus.ui.invalid.choice"),

    /** Says a value is below the smallest one the field accepts. */
    INVALID_TOO_SMALL("That is smaller than allowed.", "ultima-nexus.ui.invalid.too.small"),

    /** Says a value is above the largest one the field accepts. */
    INVALID_TOO_LARGE("That is larger than allowed.", "ultima-nexus.ui.invalid.too.large"),

    /** Says a value is shorter than the field's minimum length. */
    INVALID_TOO_SHORT("That is shorter than allowed.", "ultima-nexus.ui.invalid.too.short"),

    /** Says a value is longer than the field's maximum length. */
    INVALID_TOO_LONG("That is longer than allowed.", "ultima-nexus.ui.invalid.too.long"),

    /** Says a value does not match the shape the field requires. */
    INVALID_FORMAT("That is not in the expected format.", "ultima-nexus.ui.invalid.format"),
}

/**
 * The translated word, or the framework's own English.
 *
 * The overload callers should reach for, because it cannot be called with a key and a fallback that disagree — it takes
 * both from the constant.
 */
public fun KmpTextResolver.resolve(text: UiText): String = resolve(text.messageKey, text.text)

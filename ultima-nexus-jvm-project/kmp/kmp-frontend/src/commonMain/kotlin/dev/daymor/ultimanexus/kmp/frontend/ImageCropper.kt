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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.github.skydoves.crayfish.decode.CropSource
import com.github.skydoves.crayfish.ui.AspectRatio
import com.github.skydoves.crayfish.ui.CropAccessibility
import com.github.skydoves.crayfish.ui.CropAccessibilityAction
import com.github.skydoves.crayfish.ui.CropGestures
import com.github.skydoves.crayfish.ui.CropImage
import com.github.skydoves.crayfish.ui.CropOverlay
import com.github.skydoves.crayfish.ui.CropState
import com.github.skydoves.crayfish.ui.CropStatus
import com.github.skydoves.crayfish.ui.Cropper
import com.github.skydoves.crayfish.ui.rememberCropState
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Crops an image on the device: a frame over the picture, moved and resized by its edges and corners, the picture
 * zoomed, turned and straightened under it, and the shape the frame keeps chosen where the caller allows a choice.
 *
 * The control every photo app uses, so nobody has to learn it. Dragging inside the frame moves it; dragging an edge or
 * a corner resizes it, holding the shape when one is fixed. A pinch or a double tap zooms the picture; two quarter-turn
 * buttons turn it, and a slider straightens it by up to 45 degrees either way. *Reset* puts everything back where the
 * crop opened.
 *
 * Nothing needs a gesture. The frame takes keyboard focus: the arrow keys move it, Shift with an arrow moves that edge
 * outward, and Alt with an arrow moves it inward. A screen reader names it, reads its position as percentages of the
 * picture, and offers every move and resize as an action. Turning and straightening are buttons and a slider. Every
 * word is taken from [UiText], so it is translated with the rest of the screen.
 *
 * [aspect] is the shape the frame opens with: a record's picture is cut to the shape the server renders it at, and a
 * cropper given only that shape keeps it. [aspectChoices] offers more shapes to switch between — `null` among them is a
 * free frame of any proportions — shown as chips beside the opening one.
 *
 * Nothing leaves the device until [onConfirm], which receives the cropped image at most [maxOutputSide] pixels on its
 * longer side. What is uploaded is that crop, not the photo it came from.
 *
 * ```kotlin
 * ImageCropper(
 *     image = picked,
 *     aspect = CropAspect.SQUARE,
 *     onConfirm = { crop -> upload(codec.encodePng(crop)) },
 *     onCancel = { cropping = false },
 * )
 *
 * // A free crop, with the common shapes one tap away.
 * ImageCropper(
 *     image = picked,
 *     aspect = null,
 *     aspectChoices = CropAspect.PRESETS,
 *     onConfirm = { crop -> share(crop) },
 *     onCancel = { cropping = false },
 * )
 * ```
 *
 * @param image the picture to crop, already decoded (see [ImageCodec]).
 * @param aspect the shape the frame opens with, or `null` for a free frame.
 * @param onConfirm receives the cropped image.
 * @param onCancel invoked to abandon the crop.
 * @param modifier applied to the control.
 * @param maxOutputSide the largest side the cropped image may have.
 * @param aspectChoices further shapes the person may switch to, `null` meaning a free frame; empty keeps [aspect].
 */
@Composable
public fun ImageCropper(
    image: ImageBitmap,
    aspect: CropAspect?,
    onConfirm: (ImageBitmap) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    maxOutputSide: Int = MAX_CROP_SIDE,
    aspectChoices: List<CropAspect?> = emptyList(),
) {
    // Keyed by the image, so a second picture opens a fresh crop rather than the state saved for the first.
    key(image) {
        val source = remember { CropSource.Image(image, "ultima-nexus-crop-${image.width}x${image.height}") }
        val state = rememberCropState(source = source, initialAspectRatio = aspect.toAspectRatio())

        CropperControl(
            state = state,
            shapes = (listOf(aspect) + aspectChoices).distinct(),
            onConfirm = { crop -> onConfirm(crop.fitWithin(maxOutputSide)) },
            onCancel = onCancel,
            modifier = modifier,
        )
    }
}

@Composable
private fun CropperControl(
    state: CropState,
    shapes: List<CropAspect?>,
    onConfirm: (ImageBitmap) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier,
) {
    val scope = rememberCoroutineScope()
    var turn by remember { mutableStateOf(CropTurn()) }
    var cropping by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val shown = turn.following(state.transform.rotationDegrees)
    val ready = state.status is CropStatus.Ready && !cropping
    val accessibility = cropAccessibility()

    fun rotate(next: CropTurn) {
        turn = next
        state.rotateTo(next.degrees)
    }

    fun confirm() {
        cropping = true
        failed = false
        scope.launch {
            try {
                when (val result = state.cropToImage()) {
                    is CropImage.Success -> onConfirm(result.image)
                    is CropImage.Failure -> failed = true
                    CropImage.Cancelled -> Unit
                }
            } finally {
                cropping = false
            }
        }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(GAP),
    ) {
        Text(
            text = uiText(UiText.CROP_HINT),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(modifier = Modifier.widthIn(max = VIEWPORT_MAX).fillMaxWidth().aspectRatio(1f).clipToBounds()) {
            Cropper(
                state = state,
                modifier = Modifier.fillMaxSize(),
                gestures = CropGestures.Zoomable,
                overlay = { cropState -> CropOverlay(cropState, accessibility = accessibility) },
            )
        }
        if (shapes.size > 1) {
            ShapeChoice(shapes = shapes, chosen = state.aspectRatio, onChoose = { state.aspectRatio = it })
        }
        val straighten = uiText(UiText.STRAIGHTEN)

        Slider(
            value = shown.straighten,
            onValueChange = { angle -> rotate(shown.straightenedTo(angle)) },
            valueRange = -CropTurn.MAX_STRAIGHTEN..CropTurn.MAX_STRAIGHTEN,
            enabled = ready,
            modifier = Modifier.widthIn(max = VIEWPORT_MAX).fillMaxWidth().semantics { contentDescription = straighten },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(GAP, Alignment.CenterHorizontally)) {
            TextButton(
                onClick = { rotate(shown.turnedBy(-1)) },
                enabled = ready,
                modifier = Modifier.pointerCursor(ready),
            ) {
                Text(text = uiText(UiText.ROTATE_LEFT))
            }
            TextButton(
                onClick = { rotate(shown.turnedBy(1)) },
                enabled = ready,
                modifier = Modifier.pointerCursor(ready),
            ) {
                Text(text = uiText(UiText.ROTATE_RIGHT))
            }
            TextButton(
                onClick = {
                    turn = CropTurn()
                    state.reset()
                },
                enabled = ready,
                modifier = Modifier.pointerCursor(ready),
            ) {
                Text(text = uiText(UiText.CROP_RESET))
            }
        }
        if (failed || state.status is CropStatus.Failed) {
            Text(
                text = uiText(UiText.CROP_FAILED),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(GAP)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.pointerCursor()) {
                Text(text = uiText(UiText.CANCEL))
            }
            Button(onClick = ::confirm, enabled = ready, modifier = Modifier.pointerCursor(ready)) {
                Text(text = uiText(UiText.USE_CROP))
            }
        }
    }
}

@Composable
private fun ShapeChoice(shapes: List<CropAspect?>, chosen: AspectRatio, onChoose: (AspectRatio) -> Unit) {
    val label = uiText(UiText.CROP_SHAPE)
    val free = uiText(UiText.CROP_FREE)

    FlowRow(
        modifier = Modifier.semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(GAP, Alignment.CenterHorizontally),
    ) {
        shapes.forEach { shape ->
            val ratio = shape.toAspectRatio()

            FilterChoiceChip(selected = chosen == ratio, onClick = { onChoose(ratio) }, label = shape?.notation ?: free)
        }
    }
}

/**
 * The frame's name, action labels and position read-out, in the language of the screen.
 *
 * Remembered against the words, because the overlay compares it on every frame of a drag and a fresh instance each
 * composition would redraw it for nothing.
 */
@Composable
private fun cropAccessibility(): CropAccessibility {
    val name = uiText(UiText.CROP_AREA)
    val position = uiText(UiText.CROP_POSITION)
    val notPlaced = uiText(UiText.CROP_NOT_PLACED)
    val labels = CropAccessibilityAction.entries.associateWith { action -> uiText(action.word()) }

    return remember(name, position, notPlaced, labels) {
        CropAccessibility(
            contentDescription = name,
            label = { action -> labels.getValue(action) },
            describe = { rect, viewport ->
                if (viewport.isEmpty || rect.isEmpty || !rect.isFinite) {
                    notPlaced
                } else {
                    cropPosition(
                        template = position,
                        width = rect.width / viewport.width,
                        height = rect.height / viewport.height,
                        left = rect.left / viewport.width,
                        top = rect.top / viewport.height,
                    )
                }
            },
        )
    }
}

/**
 * The frame's position read out: [template]'s four placeholders filled with whole percentages.
 *
 * @param template the [UiText.CROP_POSITION] wording, in the screen's language.
 * @param width the frame's width, as a fraction of the picture area.
 * @param height the frame's height, as a fraction of the picture area.
 * @param left the frame's distance from the left, as a fraction of the picture area.
 * @param top the frame's distance from the top, as a fraction of the picture area.
 * @return the sentence a screen reader announces.
 */
internal fun cropPosition(template: String, width: Float, height: Float, left: Float, top: Float): String =
    listOf(width, height, left, top).foldIndexed(template) { index, sentence, fraction ->
        sentence.replace("{$index}", (fraction * PERCENT).roundToInt().toString())
    }

private fun CropAspect?.toAspectRatio(): AspectRatio = if (this == null) AspectRatio.Free else AspectRatio.Fixed(ratio)

private fun CropAccessibilityAction.word(): UiText =
    when (this) {
        CropAccessibilityAction.MoveLeft -> UiText.CROP_MOVE_LEFT
        CropAccessibilityAction.MoveUp -> UiText.CROP_MOVE_UP
        CropAccessibilityAction.MoveRight -> UiText.CROP_MOVE_RIGHT
        CropAccessibilityAction.MoveDown -> UiText.CROP_MOVE_DOWN
        CropAccessibilityAction.GrowLeft -> UiText.CROP_GROW_LEFT
        CropAccessibilityAction.ShrinkLeft -> UiText.CROP_SHRINK_LEFT
        CropAccessibilityAction.GrowTop -> UiText.CROP_GROW_TOP
        CropAccessibilityAction.ShrinkTop -> UiText.CROP_SHRINK_TOP
        CropAccessibilityAction.GrowRight -> UiText.CROP_GROW_RIGHT
        CropAccessibilityAction.ShrinkRight -> UiText.CROP_SHRINK_RIGHT
        CropAccessibilityAction.GrowBottom -> UiText.CROP_GROW_BOTTOM
        CropAccessibilityAction.ShrinkBottom -> UiText.CROP_SHRINK_BOTTOM
        CropAccessibilityAction.Reset -> UiText.CROP_RESET
    }

/** The side the square picture area may grow to, so the controls beneath it stay on screen. */
private val VIEWPORT_MAX = 320.dp

/** The rhythm between the control's parts. */
private val GAP = 12.dp

private const val PERCENT = 100f

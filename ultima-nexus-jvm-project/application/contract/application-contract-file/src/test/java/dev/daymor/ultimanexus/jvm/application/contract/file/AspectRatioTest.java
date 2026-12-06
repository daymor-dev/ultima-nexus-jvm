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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link AspectRatio}: the dimensions a rendition of a given size has in each shape.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AspectRatioTest {

    /** A rendition size. */
    private static final int SIZE = 512;

    /** The shorter side of a 16:9 rendition of {@link #SIZE}. */
    private static final int WIDE_SHORTER_SIDE = 288;

    /** The shorter side of a 2:3 rendition of {@link #SIZE}, rounded to the nearest pixel. */
    private static final int TALL_SHORTER_SIDE = 341;

    /** The width term of a banner far wider than it is tall. */
    private static final int BANNER_WIDTH = 1000;

    /** A size too small for the banner's height to reach one pixel by rounding. */
    private static final int TINY = 10;

    @Test
    void shouldGiveBothSidesTheSizeWhenSquare() {

        // Arrange
        final AspectRatio square = AspectRatio.parse("1:1");

        // Act
        final List<Integer> sides = List.of(square.widthAt(SIZE), square.heightAt(SIZE));

        // Assert
        assertThat(sides).containsExactly(SIZE, SIZE);
    }

    @Test
    void shouldGiveTheWidthTheSizeWhenLandscape() {

        // Arrange
        final AspectRatio wide = AspectRatio.parse("16:9");

        // Act
        final List<Integer> sides = List.of(wide.widthAt(SIZE), wide.heightAt(SIZE));

        // Assert
        assertThat(sides).containsExactly(SIZE, WIDE_SHORTER_SIDE);
    }

    @Test
    void shouldGiveTheHeightTheSizeWhenPortrait() {

        // Arrange
        final AspectRatio tall = AspectRatio.parse("2:3");

        // Act
        final List<Integer> sides = List.of(tall.widthAt(SIZE), tall.heightAt(SIZE));

        // Assert
        assertThat(sides).containsExactly(TALL_SHORTER_SIDE, SIZE);
    }

    @Test
    void shouldNeverNarrowEitherSideBelowOnePixel() {

        // Arrange
        final AspectRatio banner = new AspectRatio(BANNER_WIDTH, 1);

        // Act
        final int height = banner.heightAt(TINY);

        // Assert
        assertThat(height).isOne();
    }

    @Test
    void shouldWriteItselfAsItIsParsed() {

        // Arrange / Act
        final String written = AspectRatio.parse("4:3").toString();

        // Assert
        assertThat(written).isEqualTo("4:3");
    }

    @Test
    void shouldRefuseTermsThatAreNotPositive() {

        // Arrange / Act / Assert
        assertThatThrownBy(() -> new AspectRatio(0, 1)).isInstanceOf(IllegalArgumentException.class);
    }
}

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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.unit;

import com.squareup.javapoet.JavaFile;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;

/**
 * Emits {@code {Entity}ValidatorTest} — a unit test exercising
 * Bean Validation constraints on entity scalar fields.
 *
 * <p>
 * The framework does not currently surface a vendor-neutral
 * {@code ValidatorContract} interface; the canonical 5.2.B base
 * interfaces target persistence and HTTP rather than validation.
 * Until that contract lands, this emitter defers and returns
 * {@code null}. The user can still write a hand-authored test —
 * the escape-hatch detector ensures the generator never overwrites
 * one.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ValidatorUnitTestEmitter {

    private ValidatorUnitTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the validator unit test.
     *
     * @param  metadata      the entity metadata
     * @param  processorName the {@code @Generated} value
     * @param  profile       the resolved test profile
     * @return               always {@code null} — see the class
     *                       Javadoc for rationale
     */
    public static @Nullable JavaFile emit(
        final EntityMetadata metadata, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile) {

        return null;
    }
}

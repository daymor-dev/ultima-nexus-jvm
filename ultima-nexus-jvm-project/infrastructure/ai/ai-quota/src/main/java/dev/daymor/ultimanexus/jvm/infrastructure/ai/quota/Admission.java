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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.quota;

import java.time.Duration;

/**
 * Permission to call a model after waiting {@code delay}, which spaces calls to the per-minute rate.
 *
 * {@snippet :
 *
 * Admission slot = new Admission(Duration.ZERO, "gemini-3.5-flash-lite");
 * }
 *
 * @param  delay how long to wait before the call; zero when it may go now.
 * @param  model the model the call goes to.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public record Admission(Duration delay, String model) {}

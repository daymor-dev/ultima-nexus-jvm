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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

/**
 * The part of a tune the genre enrichment reads: its identifier and its title.
 *
 * {@snippet :
 *
 * TuneRow row = new TuneRow("123e4567-e89b-12d3-a456-426614174000", "Jazz at dawn");
 * }
 *
 * @param  id    the identifier, as text.
 * @param  title the title, the one field the model sees.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
record TuneRow(String id, String title) {}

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
 * A track of the enrichment example: its title, which the model sees, and its owner, which it never sees.
 *
 * {@snippet :
 *
 * GenreTrack track = new GenreTrack("t1", "Jazz at night", "someone@example.com");
 * }
 *
 * @param  id    the identifier the batch shows the model.
 * @param  title the title, the one field {@link GenreSource} declares.
 * @param  owner the owner, kept out of every prompt because it is not declared.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
record GenreTrack(String id, String title, String owner) {}

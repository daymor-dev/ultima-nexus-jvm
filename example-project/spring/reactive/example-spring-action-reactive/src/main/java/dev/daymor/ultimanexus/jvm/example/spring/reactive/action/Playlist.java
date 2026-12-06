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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.action;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Action;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Schedule;

/**
 * A playlist, with one business action of each shape on the reactive stack.
 *
 * <p>
 * {@code rename} and {@code play} mutate the playlist the path names, {@code describe} reads it,
 * {@code starter} creates one, {@code defaultName} computes without touching the store and
 * {@code archive} sweeps every playlist its filter selects. A generated functional test drives
 * each over HTTP; {@code archive} is also {@link Schedule}d, so the clock fires the same use case a
 * request would.
 * </p>
 *
 * {@snippet :
 *
 * Playlist playlist = new Playlist(null, "Road trip", 0, false);
 * }
 *
 * @param  id       The unique identifier.
 * @param  name     The playlist name (non-blank).
 * @param  plays    How often the playlist was played.
 * @param  archived Whether the playlist was archived by the sweep.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistR2dbc
@ExposeReactiveRest
@Queryable(filterable = true)
@GenerateTests
public record Playlist(@Nullable UUID id, @NotBlank String name, int plays, boolean archived) {

    /**
     * Renames the playlist — a self-mutation returning a copy under the new name.
     *
     * @param  newName The replacement name.
     * @return         A playlist carrying {@code newName}.
     */
    @Action
    public Playlist rename(final String newName) {

        return new Playlist(id, newName, plays, archived);
    }

    /**
     * Counts one play — a self-mutation that needs no request body.
     *
     * @return A playlist with one more play.
     */
    @Action
    public Playlist play() {

        return new Playlist(id, name, plays + 1, archived);
    }

    /**
     * Describes the playlist — a query that answers a value other than the playlist and writes nothing.
     *
     * @return A one-line description.
     */
    @Action
    public String describe() {

        return name + " (" + plays + " plays)";
    }

    /**
     * Creates a playlist under a name — a static factory, answered with {@code 201} and its location.
     *
     * @param  title The name of the new playlist.
     * @return       A new, unplayed playlist.
     */
    @Action
    public static Playlist starter(final String title) {

        return new Playlist(null, title, 0, false);
    }

    /**
     * Proposes a name for a new playlist — a static query that reaches no row.
     *
     * @return The proposed name.
     */
    @Action
    public static String defaultName() {

        return "Untitled";
    }

    /**
     * Archives every playlist the filter selects — a bulk action, also fired on a schedule.
     *
     * <p>
     * A scheduled run carries no request, so it passes no filter and sweeps every playlist. The cadence
     * declared here is a default: {@code ultima-nexus.schedule.tasks.archive-sweep.*} retunes it per environment.
     * </p>
     *
     * @return An archived copy of the playlist.
     */
    @Action(bulk = true)
    @Schedule(name = "archive-sweep", cron = "0 0 2 * * *", zone = "UTC")
    public Playlist archive() {

        return new Playlist(id, name, plays, true);
    }
}

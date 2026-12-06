package dev.daymor.ultimanexus.kmp.client.generated

import dev.daymor.ultimanexus.kmp.client.KmpAggregateField
import dev.daymor.ultimanexus.kmp.client.KmpGroupField

/**
 * The fields of `Play` an aggregate request may total.
 *
 * Do not edit; regenerated on every build.
 */
public enum class PlayAggregateField(override val wireName: String) : KmpAggregateField {
    PLAYED_AT("playedAt")
}

/**
 * The fields of `Play` an aggregate request may group by.
 *
 * Do not edit; regenerated on every build.
 */
public enum class PlayGroupField(override val wireName: String) : KmpGroupField {
    TRACK("track")
}

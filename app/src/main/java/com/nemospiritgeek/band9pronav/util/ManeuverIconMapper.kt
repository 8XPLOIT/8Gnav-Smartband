package com.nemospiritgeek.band9pronav.util

import androidx.annotation.DrawableRes
import com.nemospiritgeek.band9pronav.R
import com.nemospiritgeek.band9pronav.model.ManeuverType

object ManeuverIconMapper {

    @DrawableRes
    fun drawableRes(type: ManeuverType): Int = when (type) {
        ManeuverType.STRAIGHT -> R.drawable.ic_man_straight
        ManeuverType.TURN_LEFT -> R.drawable.ic_man_turn_left
        ManeuverType.TURN_RIGHT -> R.drawable.ic_man_turn_right
        ManeuverType.SLIGHT_LEFT -> R.drawable.ic_man_slight_left
        ManeuverType.SLIGHT_RIGHT -> R.drawable.ic_man_slight_right
        ManeuverType.SHARP_LEFT -> R.drawable.ic_man_sharp_left
        ManeuverType.SHARP_RIGHT -> R.drawable.ic_man_sharp_right
        ManeuverType.UTURN_LEFT -> R.drawable.ic_man_uturn_left
        ManeuverType.UTURN_RIGHT -> R.drawable.ic_man_uturn_right
        ManeuverType.ROUNDABOUT -> R.drawable.ic_man_roundabout
        ManeuverType.ROUNDABOUT_EXIT -> R.drawable.ic_man_roundabout_exit
        ManeuverType.FORK_LEFT -> R.drawable.ic_man_fork_left
        ManeuverType.FORK_RIGHT -> R.drawable.ic_man_fork_right
        ManeuverType.MERGE_LEFT -> R.drawable.ic_man_merge_left
        ManeuverType.MERGE_RIGHT -> R.drawable.ic_man_merge_right
        ManeuverType.RAMP_LEFT -> R.drawable.ic_man_ramp_left
        ManeuverType.RAMP_RIGHT -> R.drawable.ic_man_ramp_right
        ManeuverType.DEPART -> R.drawable.ic_man_depart
        ManeuverType.ARRIVE -> R.drawable.ic_man_arrive
        ManeuverType.OFF_ROUTE -> R.drawable.ic_man_offroute
    }
}

package com.scrollwise.app.brain

enum class BrainState { HEALTHY, TIRED, STRESSED, FRIED, DESTROYED }

object BrainStateMapper {
    fun fromCount(count: Int): BrainState = when {
        count < 50 -> BrainState.HEALTHY
        count < 100 -> BrainState.TIRED
        count < 150 -> BrainState.STRESSED
        count < 200 -> BrainState.FRIED
        else -> BrainState.DESTROYED
    }

    fun nextBoundary(count: Int): Int? = when {
        count < 50 -> 50
        count < 100 -> 100
        count < 150 -> 150
        count < 200 -> 200
        else -> null
    }
}

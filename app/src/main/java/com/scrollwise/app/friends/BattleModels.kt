package com.scrollwise.app.friends

enum class BattleState { WINNING, LOSING, TIED, WON_YESTERDAY, FRIEND_INACTIVE, NO_FRIENDS }
data class BattleSnapshot(val friendName:String,val myReels:Int,val friendReels:Int,val state:BattleState)

object BattleRules {
    fun state(my:Int,friend:Int): BattleState = when {
        my < friend -> BattleState.WINNING
        my > friend -> BattleState.LOSING
        else -> BattleState.TIED
    }
}

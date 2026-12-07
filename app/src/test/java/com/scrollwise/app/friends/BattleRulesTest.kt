package com.scrollwise.app.friends

import org.junit.Assert.assertEquals
import org.junit.Test

class BattleRulesTest {
    @Test fun lowerCountWins(){ assertEquals(BattleState.WINNING,BattleRules.state(10,20)); assertEquals(BattleState.LOSING,BattleRules.state(30,20)); assertEquals(BattleState.TIED,BattleRules.state(20,20)) }
}

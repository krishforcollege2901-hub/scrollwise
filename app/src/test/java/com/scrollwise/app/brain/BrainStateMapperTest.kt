package com.scrollwise.app.brain

import org.junit.Assert.assertEquals
import org.junit.Test

class BrainStateMapperTest {
    @Test fun boundaries(){
        assertEquals(BrainState.HEALTHY,BrainStateMapper.fromCount(0)); assertEquals(BrainState.HEALTHY,BrainStateMapper.fromCount(49))
        assertEquals(BrainState.TIRED,BrainStateMapper.fromCount(50)); assertEquals(BrainState.TIRED,BrainStateMapper.fromCount(99))
        assertEquals(BrainState.STRESSED,BrainStateMapper.fromCount(100)); assertEquals(BrainState.STRESSED,BrainStateMapper.fromCount(149))
        assertEquals(BrainState.FRIED,BrainStateMapper.fromCount(150)); assertEquals(BrainState.FRIED,BrainStateMapper.fromCount(199))
        assertEquals(BrainState.DESTROYED,BrainStateMapper.fromCount(200))
    }
}

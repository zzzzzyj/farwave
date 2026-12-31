package dev.farwave.radio

import org.junit.Assert.*
import org.junit.Test

class DeckTest {
    @Test fun portraitClearsWheelAndHeader() {
        for (height in listOf(608f,720f,898f,950f)) {
            val d = Deck(400f,height+48,0f,32f,0f,16f,false)
            assertEquals(360f,d.glassWidth,.001f)
            assertEquals(350f,d.grilleWidth,.001f)
            assertEquals(.8f,d.wheelScale,.001f)
            assertEquals(272f,d.wheelHitWidth,.001f)
            assertEquals(70f,d.wheelHitHeight,.001f)
            assertEquals(Tuning.pitch,d.wheelPitch,.001f)
            assertTrue(d.grilleTop < d.grilleBottom)
            assertTrue(d.grilleBottom < d.wheelY-d.wheelHitHeight/2)
            assertTrue(d.header+27f < d.glassTop)
            assertTrue(d.gearX+27f < d.switchX-27f)
            assertTrue(d.switchX+27f <= d.width)
            assertTrue(d.header >= 32f+27f)
        }
    }

    @Test fun landscapeAlignsScreenAndSpeakerAndClearsBothCutouts() {
        for (w in listOf(600f,720f,890f,1000f)) for (left in listOf(0f,32f)) {
            val d = Deck(w+32f,400f,left,0f,32f-left,0f,true)
            assertEquals(d.glassTop,d.grilleTop,.001f)
            assertEquals(d.glassTop+d.glassHeight,d.grilleBottom,.001f)
            assertTrue(d.glassLeft >= left)
            assertEquals(left+w*.041f,d.glassLeft,.001f)
            assertEquals(w*.295f,d.glassWidth,.001f)
            assertEquals(w*.466f,d.grilleWidth,.001f)
            assertEquals(w*.043f,d.grilleX-d.grilleWidth/2-d.glassLeft-d.glassWidth,.001f)
            assertEquals(left+w*.845f,d.grilleX+d.grilleWidth/2,.001f)
            assertEquals(left+w*.914f,d.wheelX,.001f)
            assertEquals(Tuning.pitch*d.wheelScale,d.wheelPitch,.001f)
            assertTrue(d.grilleX+d.grilleWidth/2 < d.wheelX-d.wheelHitWidth/2)
            assertTrue(d.wheelX+d.wheelHitWidth/2 <= w+left)
            assertTrue(d.header+27f < d.glassTop)
            assertTrue(d.switchX+27f <= w+left)
            assertTrue(d.gearX+27f < d.switchX-27f)
            assertEquals(d.wheelX,d.switchX,.001f)
            assertTrue(d.header >= 27f)
        }
    }
}

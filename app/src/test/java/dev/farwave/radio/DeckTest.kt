package dev.farwave.radio

import org.junit.Assert.*
import org.junit.Test

class DeckTest {
    @Test fun portraitClearsWheelAndHeader() {
        for (height in listOf(608f,720f,898f,950f)) {
            val d = Deck(400f,height+48,0f,32f,0f,16f,false)
            assertEquals(360f,d.glassWidth,.001f)
            assertEquals(350f,d.grilleWidth,.001f)
            assertTrue(d.grilleTop < d.grilleBottom)
            assertTrue(d.grilleBottom < d.wheelY-d.wheelHitHeight/2)
            assertTrue(d.header+27f < d.glassTop)
            assertTrue(d.gearX+27f < d.switchX-42f)
            assertTrue(d.switchX+42f <= d.width)
        }
    }

    @Test fun landscapeAlignsScreenAndSpeakerAndClearsBothCutouts() {
        for (w in listOf(600f,720f,890f,1000f)) for (left in listOf(0f,32f)) {
            val d = Deck(w+32f,400f,left,0f,32f-left,0f,true)
            assertEquals(d.glassTop,d.grilleTop,.001f)
            assertEquals(d.glassTop+d.glassHeight,d.grilleBottom,.001f)
            assertTrue(d.glassLeft >= left)
            assertEquals(w*.367f,d.glassWidth,.001f)
            assertEquals(left+w*.455f,d.grilleX-d.grilleWidth/2,.001f)
            assertEquals(left+w*.845f,d.grilleX+d.grilleWidth/2,.001f)
            assertTrue(d.glassLeft+d.glassWidth < d.grilleX-d.grilleWidth/2)
            assertTrue(d.grilleX+d.grilleWidth/2 < d.wheelX-d.wheelHitWidth/2)
            assertTrue(d.wheelX+d.wheelHitWidth/2 <= w+left)
            assertTrue(d.header+27f < d.glassTop)
            assertTrue(d.switchX+42f <= w+left)
            assertTrue(d.gearX+27f < d.switchX-42f)
        }
    }
}

package dev.farwave.radio

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class TuningTest {
    @Test fun shortSwipesStepExactlyOnceInEitherDirection() {
        for (dir in listOf(-1,1)) {
            assertEquals(0, Tuning.shortStroke(dir*.20f,dir*12f))
            assertEquals(dir, Tuning.shortStroke(dir*.30f,0f))
            assertEquals(dir, Tuning.shortStroke(dir*.30f,-dir*.1f))
            assertEquals(dir, Tuning.shortStroke(dir*.95f,dir*20f))
            assertEquals(0, Tuning.shortStroke(dir*.35f,-dir*4f))
            assertNull(Tuning.shortStroke(dir*1.1f,dir*14f))
        }
    }

    @Test fun detentsPreserveAngleAcrossBothWraps() {
        val start = Tuning.angularTravel(3.25f)
        assertEquals(start, Tuning.angularTravel(3f)+Tuning.angularTravel(.25f),1e-7)
        assertEquals(0.0,start+Tuning.angularTravel(-3.25f),1e-7)
        assertNotEquals(0f,Tuning.project(Tuning.angularTravel(5f)),.01f)
        assertEquals(Tuning.project(start),Tuning.project(start+2*PI),.00001f)
    }

    @Test fun flutesNarrowTowardsEdgesAndFollowFinger() {
        val pitch = Tuning.project(Tuning.step)
        val edge = Tuning.project(1.1+Tuning.step)-Tuning.project(1.1)
        assertTrue(edge > 0 && edge < pitch*.5f)
        assertEquals(-Tuning.pitch*.01f,Tuning.project(Tuning.angularTravel(.01f)),.001f)
        assertEquals(Tuning.project(.2),-Tuning.project(-.2),.001f)
    }

    @Test fun coastComesToRestWithoutReversal() {
        for (v in -30..30) for (d in -17..17) {
            val coast = Tuning.Coast(d*.13f,v.toFloat())
            assertEquals(coast.from,coast.at(0f),0f)
            val sign = sign(coast.target-coast.from)
            var previous = coast.from
            for (n in 1..100) {
                val next=coast.at(n*.01f)
                assertTrue((next-previous)*sign >= -.00001f)
                previous=next
            }
            assertEquals(coast.target.toFloat(),coast.at(1.01f),0f)
            assertTrue(abs(coast.target - coast.at(.999f)) < .0001f)
        }
    }

    @Test fun catchAndSnapToNearest() {
        val coast=Tuning.Coast(.25f,20f)
        val grab=coast.at(.32f)
        val caught=Tuning.Coast(grab,0f)
        assertTrue(coast.target>1)
        assertEquals(grab,caught.at(0f),0f)
        assertEquals(grab.roundToInt(),caught.target)
        assertEquals(0,Tuning.Coast(-.32f,0f).target)
        assertEquals(-1,Tuning.Coast(-.63f,0f).target)
    }
}

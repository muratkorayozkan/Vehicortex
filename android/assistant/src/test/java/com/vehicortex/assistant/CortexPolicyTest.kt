package com.vehicortex.assistant

import org.junit.Assert.*
import org.junit.Test

class CortexPolicyTest {
    @Test fun transcriptBounded() {
        assertEquals("merhaba dünya", CortexPolicy.transcript(" merhaba ", " dünya "))
        assertEquals("merhaba", CortexPolicy.transcript("merhaba", ""))
        assertEquals("", CortexPolicy.transcript("", " "))
        assertEquals(360, CortexPolicy.transcript("x".repeat(400), "y").length)
    }
    @Test fun noTrainedWakeModelFailsClosed() {
        val engine = WakeWordEngine.unavailable()
        assertFalse(engine.ready)
        assertFalse(CortexPolicy.canWake(true,true,engine.ready))
        assertFalse(engine.detects(ShortArray(WakeWordEngine.WINDOW_SAMPLES) { Short.MAX_VALUE }))
        assertFalse(engine.detects(ShortArray(0)))
        engine.close()
        assertFalse(engine.ready)
    }
    @Test fun wakeScoreAndPcmContract() {
        assertEquals(-1f,WakeWordPolicy.normalize(Short.MIN_VALUE),0f)
        assertEquals(0f,WakeWordPolicy.normalize(0),0f)
        assertTrue(WakeWordPolicy.normalize(Short.MAX_VALUE) < 1f)
        assertTrue(WakeWordPolicy.accepts(0.9f,0.9f))
        assertFalse(WakeWordPolicy.accepts(0.89f,0.9f))
        for (bad in listOf(Float.NaN,Float.POSITIVE_INFINITY,-0.1f,1.1f)) {
            assertFalse(WakeWordPolicy.accepts(bad,0.9f))
            assertFalse(WakeWordPolicy.accepts(1f,bad))
        }
        assertFalse(WakeWordPolicy.accepts(1f,0f))
    }
    @Test fun captureRequiresAllConditions() {
        for (foreground in listOf(false,true)) for (focus in listOf(false,true))
            for (blocked in listOf(false,true)) for (permission in listOf(false,true))
                assertEquals(foreground&&focus&&!blocked&&permission,CortexPolicy.canCapture(foreground,focus,blocked,permission))
    }
    @Test fun wakeRequiresHomeModelAndSetting() {
        assertTrue(CortexPolicy.canWake(true,true,true))
        assertFalse(CortexPolicy.canWake(false,true,true))
        assertFalse(CortexPolicy.canWake(true,false,true))
        assertFalse(CortexPolicy.canWake(true,true,false))
    }
    @Test fun keyActivationGate() {
        assertTrue(CortexPolicy.canActivateKey(true,true,false,false))
        assertFalse(CortexPolicy.canActivateKey(false,true,false,false))
        assertFalse(CortexPolicy.canActivateKey(true,false,false,false))
        assertFalse(CortexPolicy.canActivateKey(true,true,true,false))
        assertFalse(CortexPolicy.canActivateKey(true,true,false,true))
    }
    @Test fun voiceKeyRequiresMatchingUncancelledPair() {
        val key = VoiceKeyPress()
        assertFalse(key.release(1,false))
        assertFalse(key.press(1,1))
        assertTrue(key.press(1,0))
        assertTrue(key.press(1,2))
        assertTrue(key.release(1,false))
        assertFalse(key.release(1,false))
        assertTrue(key.press(1,0))
        assertFalse(key.release(1,true))
        assertTrue(key.press(1,0))
        assertFalse(key.release(2,false))
        assertTrue(key.press(1,0))
        key.clear()
        assertFalse(key.release(1,false))
        assertTrue(key.press(1,0))
        assertFalse(key.press(2,0))
        assertFalse(key.release(2,false))
    }
    @Test fun archivePathsConfined() {
        val root="vosk-model-small-tr-0.3"
        assertEquals("",CortexPolicy.modelEntry("$root/",root))
        assertEquals("am/final.mdl",CortexPolicy.modelEntry("$root/am/final.mdl",root))
        assertEquals("final.mdl",CortexPolicy.modelEntry("$root/final.mdl",root))
        for (bad in listOf("../x","/etc/passwd","other/model","$root/../x","$root/a/../../x","$root/a//x","$root/a\\x","$root/C:/x","$root/.ready","$root/a/./x","$root/a\u0000x")) assertNull(bad,CortexPolicy.modelEntry(bad,root))
    }
}

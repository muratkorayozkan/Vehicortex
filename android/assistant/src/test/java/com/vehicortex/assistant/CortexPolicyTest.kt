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
    @Test fun exactWakeWords() {
        for (phrase in listOf("Hey Cortex", "HEY KORTEKS!", " hey   korteks ")) assertTrue(phrase, CortexPolicy.wakePhrase(phrase))
        for (phrase in listOf(null,"","hey","cortex","hey cortex aç","TV hey cortex","hey korteksler","hey cort ex")) assertFalse(phrase.orEmpty(), CortexPolicy.wakePhrase(phrase))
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
    @Test fun archivePathsConfined() {
        val root="vosk-model-small-tr-0.3"
        assertEquals("",CortexPolicy.modelEntry("$root/",root))
        assertEquals("am/final.mdl",CortexPolicy.modelEntry("$root/am/final.mdl",root))
        assertEquals("final.mdl",CortexPolicy.modelEntry("$root/final.mdl",root))
        for (bad in listOf("../x","/etc/passwd","other/model","$root/../x","$root/a/../../x","$root/a//x","$root/a\\x","$root/C:/x","$root/.ready","$root/a/./x","$root/a\u0000x")) assertNull(bad,CortexPolicy.modelEntry(bad,root))
    }
}

package com.jamalzadeh.waggle.ui.screen.kit

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BaseUrlTest {
    @Test
    fun onlyPlainHttpToAnotherMachineIsFlagged() {
        assertFalse(sendsKeyInClear("https://api.groq.com/openai/v1"))
        assertFalse(sendsKeyInClear("http://localhost:11434/v1"))
        assertFalse(sendsKeyInClear("http://127.0.0.1:1234/v1"))
        assertFalse(sendsKeyInClear("http://10.0.2.2:11434/v1"))
        assertTrue(sendsKeyInClear("http://192.168.1.20:11434/v1"))
        assertTrue(sendsKeyInClear("HTTP://llm.example.com/v1"))
    }
}

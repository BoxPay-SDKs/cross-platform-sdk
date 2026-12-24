package com.crossplatform.sdk.presentation.screens

import com.crossplatform.sdk.presentation.withAutoSubmit
import kotlin.test.Test
import kotlin.test.assertEquals

class WithAutoSubmitTest {

    private val script = "<script>document.getElementById('autosubmit-form').submit();</script>"

    @Test
    fun addsScriptToAutoSubmitForm() {
        val html = "<form id='autosubmit-form' method='post'></form>"
        assertEquals(html + script, withAutoSubmit(html))
    }

    @Test
    fun leavesNormalHtmlUnchanged() {
        val html = "<h1>Hello</h1>"
        assertEquals(html, withAutoSubmit(html))
    }

    @Test
    fun doesNotSubmitTwice() {
        val html = "<form id='autosubmit-form'></form><script>document.forms[0].submit()</script>"
        assertEquals(html, withAutoSubmit(html))
    }
}

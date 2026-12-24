package com.crossplatform.sdk.presentation.screens

import com.crossplatform.sdk.presentation.withAutoSubmit
import kotlin.test.Test
import kotlin.test.assertEquals

class WithAutoSubmitTest {

    private val form = "<form id='autosubmit-form' method='post'></form>"
    private val script = "<script>var f=document.getElementById('autosubmit-form');" +
        "if(f && !window.__bpSubmitted){window.__bpSubmitted=true; f.submit();}</script>"

    private fun assertUnchanged(html: String) = assertEquals(html, withAutoSubmit(html))

    @Test
    fun addsScriptToAutoSubmitForm() {
        assertEquals(form + script, withAutoSubmit(form))
    }

    @Test
    fun acceptsDoubleQuotedId() {
        val html = """<form method="post" id="autosubmit-form"></form>"""
        assertEquals(html + script, withAutoSubmit(html))
    }

    @Test
    fun leavesNormalHtmlUnchanged() = assertUnchanged("<h1>Hello</h1>")

    @Test
    fun ignoresIdTextInComment() {
        assertUnchanged("<!-- <form id='autosubmit-form'> --><h1>Hello</h1>")
    }

    @Test
    fun ignoresFormWithAnotherId() {
        assertUnchanged("<form id='autosubmit-form-2'></form>")
        assertUnchanged("<form id='pay'></form>")
    }

    @Test
    fun leavesPageWithDotSubmitAlone() {
        assertUnchanged(form + "<script>document.forms[0].submit()</script>")
    }

    @Test
    fun leavesPageWithSpacedSubmitAlone() {
        assertUnchanged(form + "<script>var form=document.forms[0]; form.submit ()</script>")
    }

    @Test
    fun leavesPageWithRequestSubmitAlone() {
        assertUnchanged(form + "<script>document.forms[0].requestSubmit()</script>")
    }

    @Test
    fun leavesPageWithOnloadSubmitAlone() {
        assertUnchanged("<body onload=\"document.forms[0].submit()\">$form</body>")
    }
}

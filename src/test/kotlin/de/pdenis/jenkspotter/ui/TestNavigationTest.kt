package de.pdenis.jenkspotter.ui

import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import de.pdenis.jenkspotter.api.FailedTest

class TestNavigationTest : BasePlatformTestCase() {
    private fun failed(className: String, name: String) = FailedTest(className, name, null, "FAILED", 0.1)

    private fun find(test: FailedTest) = ReadAction.compute<Pair<com.intellij.openapi.vfs.VirtualFile, Int>?, RuntimeException> {
        TestNavigation.find(project, test)
    }

    override fun tearDown() {
        try {
            FileEditorManager.getInstance(project).openFiles.forEach(FileEditorManager.getInstance(project)::closeFile)
        } finally {
            super.tearDown()
        }
    }

    fun `test finds the class file and the offset of the method`() {
        val text = "package com.acme\n\nclass OrderTest {\n    fun setUp() {}\n    fun placesOrder() {}\n}\n"
        val file = myFixture.addFileToProject("src/com/acme/OrderTest.kt", text).virtualFile

        val found = find(failed("com.acme.OrderTest", "placesOrder"))

        assertEquals(file, found?.first)
        assertEquals(text.indexOf("placesOrder"), found?.second)
    }

    fun `test parameters and nested classes are stripped before searching`() {
        val text = "class PriceTest {\n    void otherTest() {}\n    void rounds(int value) {}\n}\n"
        val file = myFixture.addFileToProject("src/PriceTest.java", text).virtualFile

        val found = find(failed("com.acme.PriceTest\$Nested", "rounds(int)[1]"))

        assertEquals(file, found?.first)
        assertEquals(text.indexOf("rounds"), found?.second)
    }

    fun `test python tests are found by module name`() {
        val file = myFixture.addFileToProject("tests/test_orders.py", "def test_total():\n    pass\n").virtualFile

        assertEquals(file, find(failed("tests.test_orders.OrdersTest", "test_total"))?.first)
    }

    fun `test unknown method opens at the start, unknown class is not found`() {
        myFixture.addFileToProject("src/CartTest.kt", "class CartTest\n")

        assertEquals(0, find(failed("CartTest", "missing"))?.second)
        assertNull(find(failed("com.acme.NoSuchTest", "x")))
    }

    fun `test open shows the file with the caret on the method`() {
        val text = "class OrderTest {\n    fun setUp() {}\n    fun placesOrder() {}\n}\n"
        val file = myFixture.addFileToProject("src/OrderTest.kt", text).virtualFile

        val editor = TestNavigation.open(project, file, text.indexOf("placesOrder"))

        assertNotNull(editor)
        assertEquals(file, editor!!.virtualFile)
        assertEquals(text.indexOf("placesOrder"), editor.caretModel.offset)
        assertEquals(file, FileEditorManager.getInstance(project).selectedFiles.single())
    }
}

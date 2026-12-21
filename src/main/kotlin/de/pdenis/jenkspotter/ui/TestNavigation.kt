package de.pdenis.jenkspotter.ui

import com.intellij.openapi.editor.Editor
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.search.FilenameIndex
import com.intellij.psi.search.GlobalSearchScope
import de.pdenis.jenkspotter.api.FailedTest

/** Finds the source of a failed Jenkins test in the open project and opens it at the test method. */
object TestNavigation {
    private val EXTENSIONS = listOf("java", "kt", "groovy", "scala", "cs", "ts", "js", "php", "rb")

    /**
     * The test class file (any language whose file is named like the class or module) and the offset
     * of the test method in it, 0 if the method is not found. Needs a read action and smart mode.
     */
    fun find(project: Project, test: FailedTest): Pair<VirtualFile, Int>? {
        val scope = GlobalSearchScope.projectScope(project)
        val simple = test.simpleClassName.substringBefore('$')
        val candidates = EXTENSIONS.map { "$simple.$it" } +
            listOf(test.className.substringBeforeLast('.').substringAfterLast('.') + ".py", test.className.substringAfterLast('.') + ".py")
        val method = test.name.substringBefore('(').substringBefore('[').trim()
        val file = candidates.asSequence().flatMap { FilenameIndex.getVirtualFilesByName(it, scope).asSequence() }.firstOrNull()
            ?: return null
        val text = String(file.contentsToByteArray(), file.charset)
        return file to (Regex("\\b${Regex.escape(method)}\\b").find(text)?.range?.first ?: 0)
    }

    /**
     * Opens [file] at [offset] and returns its editor, null if no text editor shows it. Uses navigate()
     * because the blocking FileEditorManager.open* methods are deprecated since 2026.3 and their
     * non-blocking replacements do not exist on the since-build.
     */
    fun open(project: Project, file: VirtualFile, offset: Int): Editor? {
        OpenFileDescriptor(project, file, offset).navigate(true)
        return FileEditorManager.getInstance(project).selectedTextEditor?.takeIf { it.virtualFile == file }
    }
}

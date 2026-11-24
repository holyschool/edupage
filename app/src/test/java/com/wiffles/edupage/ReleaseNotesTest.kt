package com.wiffles.edupage

import com.wiffles.edupage.ui.update.ReleaseNotesLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesTest {

    @Test
    fun firstScreenshot_becomesBannerAndLeavesTheInlineNotes() {
        val notes = ReleaseNotesLoader.parse(
            """
            ![New update screen](https://user-images.githubusercontent.com/1/shot.png)

            ## What's new
            - Faster sync
            - New bottom bar
            """.trimIndent(),
        )

        assertEquals("https://user-images.githubusercontent.com/1/shot.png", notes.bannerUrl)
        assertFalse(notes.markdown.contains("New update screen"))
        assertTrue(notes.markdown.contains("## What's new"))
        assertTrue(notes.markdown.contains("- Faster sync"))
    }

    @Test
    fun htmlImage_supportsWidthAndSingleQuotes() {
        val notes = ReleaseNotesLoader.parse(
            """<p align="center"><img src='https://example.com/banner.jpg' width="100%" /></p>
                Text below
            """.trimIndent(),
        )

        assertEquals("https://example.com/banner.jpg", notes.bannerUrl)
        assertTrue(notes.markdown.contains("Text below"))
        assertFalse(notes.markdown.contains("<img"))
    }

    @Test
    fun badges_areDroppedAndNeverUsedAsBanner() {
        val notes = ReleaseNotesLoader.parse(
            """
            <p align="center"><img src="https://img.shields.io/badge/build-passing-green.svg" /></p>
            ![Badge](https://img.shields.io/github/v/release/holyschool/edupage)

            Fixed a crash on startup.
            """.trimIndent(),
        )

        assertNull(notes.bannerUrl)
        assertFalse(notes.markdown.contains("<img"))
        assertFalse(notes.markdown.contains("shields.io"))
        assertTrue(notes.markdown.contains("Fixed a crash on startup."))
    }

    @Test
    fun secondImage_staysInlineWhenTheFirstIsTheBanner() {
        val notes = ReleaseNotesLoader.parse(
            """
            ![First](https://example.com/one.png)
            ![Second](https://example.com/two.png)
            Body
            """.trimIndent(),
        )

        assertEquals("https://example.com/one.png", notes.bannerUrl)
        assertTrue(notes.markdown.contains("https://example.com/two.png"))
        assertFalse(notes.markdown.contains("https://example.com/one.png"))
    }

    @Test
    fun htmlComments_areRemoved() {
        val notes = ReleaseNotesLoader.parse(
            """
            <!-- internal note -->
            Visible text
            """.trimIndent(),
        )

        assertFalse(notes.markdown.contains("internal note"))
        assertEquals("Visible text", notes.markdown)
    }

    @Test
    fun plainText_isUnchanged() {
        val notes = ReleaseNotesLoader.parse("Just a plain changelog entry")

        assertNull(notes.bannerUrl)
        assertEquals("Just a plain changelog entry", notes.markdown)
    }
}
package com.dev.composereader.sample

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import org.junit.Rule
import org.junit.Test

class SampleNavigationTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun opensCollectionNavigatesToFb2AndResumes() {
        rule.onNodeWithText("TXT + FB2 collection").performClick()
        awaitText("Contents")
        rule.onNodeWithText("Contents").performClick()
        selectChapterTwo()
        awaitText("Chapter Two")
        rule.onNodeWithText("Back").performClick()
        rule.onNodeWithText("Continue reading").performClick()
        awaitText("Chapter Two")
    }

    @Test
    fun savesBookmarkAndReturnsToIt() {
        rule.onNodeWithText("FB2 book").performClick()
        awaitText("Chapter One")
        rule.onNodeWithText("Marks").performClick()
        rule.onNodeWithText("Save current position").performClick()
        rule.onNodeWithText("Done").performClick()
        rule.onNodeWithText("Contents").performClick()
        selectChapterTwo()
        awaitText("Chapter Two")
        rule.onNodeWithText("Marks").performClick()
        rule.onNodeWithText("Go to bookmark").performClick()
        awaitText("Chapter One")
    }

    private fun awaitText(text: String) {
        try {
            rule.waitUntil(10_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        } catch (error: ComposeTimeoutException) {
            throw AssertionError("Missing $text\n${rule.onRoot().printToString()}", error)
        }
        rule.onNodeWithText(text).assertIsDisplayed()
    }

    private fun selectChapterTwo() {
        rule.onNode(hasText("Chapter Two") and hasAnyAncestor(isDialog())).performClick()
    }
}

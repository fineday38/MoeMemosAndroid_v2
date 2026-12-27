package me.mudkip.moememos.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MemoListTitleTest {
    @Test
    fun usesFirstNonBlankLine() {
        assertEquals("장보기 목록", memoListTitle("\n\n장보기 목록\n우유"))
    }

    @Test
    fun stripsBlockMarkers() {
        assertEquals("제목", memoListTitle("## 제목"))
        assertEquals("할 일", memoListTitle("- [ ] 할 일"))
        assertEquals("done", memoListTitle("> * [x] done"))
        assertEquals("first", memoListTitle("1. first"))
    }

    @Test
    fun stripsInlineMarkers() {
        assertEquals("굵게 and code", memoListTitle("**굵게** and `code`"))
        assertEquals("see docs now", memoListTitle("see [docs](https://example.com) *now*"))
        assertEquals("photo", memoListTitle("![photo](a.png)"))
    }

    @Test
    fun keepsLiteralSymbols() {
        assertEquals("snake_case_name", memoListTitle("snake_case_name"))
        assertEquals("2 * 3 * 4", memoListTitle("2 * 3 * 4"))
        assertEquals("fix #android bug", memoListTitle("fix #android bug"))
    }

    @Test
    fun skipsFencesRulesAndImagesWithoutText() {
        assertEquals("val a = 1", memoListTitle("```kotlin\nval a = 1\n```"))
        assertEquals("after", memoListTitle("---\n![](a.png)\nafter"))
    }

    @Test
    fun prefersTextOverTagOnlyLine() {
        assertEquals("본문", memoListTitle("#일기 #여행\n본문"))
        assertEquals("#일기 #여행", memoListTitle("#일기 #여행"))
    }

    @Test
    fun returnsNullWithoutText() {
        assertNull(memoListTitle(""))
        assertNull(memoListTitle(" \n![](a.png)"))
    }
}

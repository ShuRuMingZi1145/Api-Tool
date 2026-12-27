package com.example.apitool.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OpMarkersTest {

    @Test
    fun `read marker parses type and path`() {
        val ops = OpMarkers.parse("【READ:a.txt】")
        assertEquals(1, ops.size)
        assertEquals("READ", ops[0].type)
        assertEquals("a.txt", ops[0].path)
        assertEquals("", ops[0].content)
    }

    @Test
    fun `write marker captures content up to end marker`() {
        val ops = OpMarkers.parse("【WRITE:a.txt】hello world【END_WRITE】")
        assertEquals(1, ops.size)
        assertEquals("WRITE", ops[0].type)
        assertEquals("a.txt", ops[0].path)
        assertEquals("hello world", ops[0].content)
    }

    @Test
    fun `write marker without end marker yields no op`() {
        val ops = OpMarkers.parse("【WRITE:a.txt】hello world")
        assertTrue(ops.isEmpty())
    }

    @Test
    fun `multiple markers are all parsed`() {
        val ops = OpMarkers.parse(
            "【READ:a.txt】\n【WRITE:b.txt】content here【END_WRITE】\n【LIST:src】"
        )
        assertEquals(3, ops.size)
        assertEquals("READ", ops[0].type)
        assertEquals("a.txt", ops[0].path)
        assertEquals("WRITE", ops[1].type)
        assertEquals("b.txt", ops[1].path)
        assertEquals("content here", ops[1].content)
        assertEquals("LIST", ops[2].type)
        assertEquals("src", ops[2].path)
    }

    @Test
    fun `text without markers yields no ops`() {
        assertTrue(OpMarkers.parse("just some text").isEmpty())
    }
}

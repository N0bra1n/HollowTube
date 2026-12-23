package com.nobrain.hollowtube.ui.screens.player

import java.io.ByteArrayInputStream
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test

class RangeResponseTest {
    @Test
    fun acceptsFullResponseAtStartOfResource() {
        assertEquals(
            FullResponseRange(bytesToSkip = 0L, bytesToRead = 8_000L),
            resolveFullResponseRange(
                position = 0L,
                remainingBytes = Long.MAX_VALUE,
                contentLength = 8_000L,
                requestedLength = 2_000L,
            ),
        )
    }

    @Test
    fun doesNotReadBeyondFiniteDataSpecLength() {
        assertEquals(
            FullResponseRange(bytesToSkip = 0L, bytesToRead = 1_000L),
            resolveFullResponseRange(
                position = 0L,
                remainingBytes = 1_000L,
                contentLength = 8_000L,
                requestedLength = 2_000L,
            ),
        )
    }

    @Test
    fun resumesAtRequestedPositionWhenServerIgnoresRange() {
        assertEquals(
            FullResponseRange(bytesToSkip = 2_000L, bytesToRead = 6_000L),
            resolveFullResponseRange(
                position = 2_000L,
                remainingBytes = Long.MAX_VALUE,
                contentLength = 8_000L,
                requestedLength = 2_000L,
            ),
        )
    }

    @Test
    fun skipsBytesToRequestedPosition() {
        val response = ByteArrayInputStream(byteArrayOf(1, 2, 3, 4))

        skipFully(response, 3L)

        assertEquals(4, response.read())
    }

    @Test(expected = IOException::class)
    fun rejectsPositionPastEndOfFullResponse() {
        resolveFullResponseRange(
            position = 8_001L,
            remainingBytes = Long.MAX_VALUE,
            contentLength = 8_000L,
            requestedLength = 2_000L,
        )
    }
}

package com.nobrain.hollowtube.data.innertube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioTrackSelectionTest {
    @Test
    fun selectsOriginalTrackInsteadOfEarlierDub() {
        val dubbed = track("uk", isOriginal = false)
        val original = track("ja", isOriginal = true)

        assertEquals(original, selectInitialAudioTrack(listOf(dubbed, original)))
    }

    @Test
    fun fallsBackToFirstAvailableTrackWhenOriginalIsUnknown() {
        val firstTrack = track("uk", isOriginal = false)
        val secondTrack = track("en", isOriginal = false)

        assertEquals(firstTrack, selectInitialAudioTrack(listOf(firstTrack, secondTrack)))
    }

    @Test
    fun returnsNullWhenNoAudioTracksAreAvailable() {
        assertNull(selectInitialAudioTrack(emptyList()))
    }

    private fun track(languageCode: String, isOriginal: Boolean) = AudioTrackOption(
        id = languageCode,
        label = languageCode,
        languageCode = languageCode,
        url = "https://example.com/$languageCode",
        isOriginal = isOriginal,
    )
}

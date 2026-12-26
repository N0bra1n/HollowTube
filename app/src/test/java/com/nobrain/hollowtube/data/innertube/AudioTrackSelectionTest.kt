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

    @Test
    fun selectsHighestBitrateStereoNonDrcPerAudioTrack() {
        val lowBitrate = AudioTrackOption(
            id = "en:original",
            label = "English",
            languageCode = "en",
            url = "https://example.com/low",
            isOriginal = true,
            bitrate = 48_000,
            isStereo = true,
            isDrc = false,
        )
        val highBitrate = lowBitrate.copy(
            url = "https://example.com/high",
            bitrate = 160_000,
        )
        val drcTrack = lowBitrate.copy(
            url = "https://example.com/drc",
            bitrate = 165_000,
            isDrc = true,
        )
        val surroundTrack = lowBitrate.copy(
            url = "https://example.com/51",
            bitrate = 384_000,
            isStereo = false,
        )

        val selected = selectBestAudioTracks(listOf(lowBitrate, drcTrack, surroundTrack, highBitrate))
        assertEquals(listOf(highBitrate), selected)
    }

    private fun track(languageCode: String, isOriginal: Boolean) = AudioTrackOption(
        id = languageCode,
        label = languageCode,
        languageCode = languageCode,
        url = "https://example.com/$languageCode",
        isOriginal = isOriginal,
    )
}

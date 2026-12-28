// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.data.spotify

import com.music.audify.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistImportCommitTest {
    private fun song(id: String) = Song(id, "Track $id", "Artist", null)

    @Test
    fun `merge puts new tracks first and preserves order without duplicates`() {
        val existing = LocalPlaylist("local-1", "Mix", listOf(song("a"), song("b")))

        val merged = mergeImportedSongs(existing, listOf(song("b"), song("c"), song("c"), song("d")))

        assertEquals(listOf("c", "d", "a", "b"), merged.songs.map { it.videoId })
        assertEquals(listOf("a", "b"), existing.songs.map { it.videoId })
    }

    @Test
    fun `merge removes duplicates already stored in an older playlist`() {
        val existing = LocalPlaylist("local-1", "Mix", listOf(song("a"), song("a"), song("b")))

        val merged = mergeImportedSongs(existing, listOf(song("b"), song("c"), song("c")))

        assertEquals(listOf("c", "a", "b"), merged.songs.map { it.videoId })
    }

    @Test
    fun `local tracks without video ids stay distinct by uri`() {
        val first = Song("", "Local", "Artist", null, localUri = "content://media/1")
        val duplicate = first.copy(title = "Updated title")
        val second = first.copy(localUri = "content://media/2")

        assertEquals(listOf("content://media/1", "content://media/2"),
            distinctPlaylistSongs(listOf(first, duplicate, second)).map { it.localUri })
    }

    @Test
    fun `backup restore accepts local uri or path when video id is absent`() {
        assertEquals(true, hasPlaylistSongIdentity("", "content://media/1", null))
        assertEquals(true, hasPlaylistSongIdentity(null, null, "/storage/music/track.flac"))
        assertEquals(false, hasPlaylistSongIdentity("", null, null))
    }

    @Test
    fun `removing a local playlist song matches its uri instead of blank video id`() {
        val first = Song("", "Local one", "Artist", null, localUri = "content://media/1")
        val second = Song("", "Local two", "Artist", null, localUri = "content://media/2")
        assertEquals(true, samePlaylistSong(first, first.copy(title = "Renamed metadata")))
        assertEquals(false, samePlaylistSong(first, second))
    }
}

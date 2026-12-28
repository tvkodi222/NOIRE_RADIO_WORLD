package com.noire.radioworld

import android.content.Context
import android.net.Uri

object FavoriteTransfer {
    fun write(context: Context, uri: Uri, stations: List<SavedStation>) {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(FavoritesCodec.encode(stations).toByteArray())
        }
    }

    fun read(context: Context, uri: Uri): List<SavedStation> =
        context.contentResolver.openInputStream(uri)?.use { input ->
            FavoritesCodec.decode(input.readBytes().toString(Charsets.UTF_8))
        } ?: emptyList()
}

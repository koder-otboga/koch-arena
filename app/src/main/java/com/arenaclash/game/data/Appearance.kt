package com.arenaclash.game.data

import android.content.Context
import java.io.File

object Appearance {
    const val FILE_NAME = "player_photo.jpg"

    fun photoFile(context: Context): File = File(context.filesDir, FILE_NAME)

    fun hasPhoto(context: Context): Boolean = photoFile(context).exists()

    fun clear(context: Context) {
        photoFile(context).delete()
    }
}

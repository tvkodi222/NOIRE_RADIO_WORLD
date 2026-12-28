package com.noire.radioworld

import android.content.Context
import radio.icons.IconCache
import radio.icons.IconResolver
import java.io.File

object Icons {
    @Volatile private var instance: IconResolver? = null
    fun get(ctx: Context): IconResolver =
        instance ?: synchronized(this) {
            instance ?: IconResolver(
                cache = IconCache(File(ctx.applicationContext.cacheDir, "station_icons"), assets = ctx.applicationContext.assets)
            ).also { instance = it }
        }
}

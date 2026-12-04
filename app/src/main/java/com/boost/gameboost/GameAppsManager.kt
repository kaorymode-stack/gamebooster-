package com.boost.gameboost

import android.content.Context
import android.content.pm.ApplicationInfo

object GameAppsManager {

    fun getInstalledGames(context: Context): List<GameApp> {
        val pm = context.packageManager
        return pm.getInstalledApplications(0)
            .filter { info ->
                (info.flags and ApplicationInfo.FLAG_IS_GAME) != 0 ||
                    info.category == ApplicationInfo.CATEGORY_GAME
            }
            .mapNotNull { info ->
                pm.getLaunchIntentForPackage(info.packageName) ?: return@mapNotNull null
                GameApp(
                    name = pm.getApplicationLabel(info).toString(),
                    packageName = info.packageName,
                    icon = pm.getApplicationIcon(info.packageName)
                )
            }
            .sortedBy { it.name }
    }
}
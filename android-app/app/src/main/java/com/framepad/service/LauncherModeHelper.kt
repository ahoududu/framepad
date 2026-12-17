package com.framepad.service

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

object LauncherModeHelper {
  private const val ALIAS_CLASS = "com.framepad.LauncherAlias"

  fun isEnabled(context: Context): Boolean {
    return runCatching {
      val pm = context.packageManager
      val cn = ComponentName(context.packageName, ALIAS_CLASS)
      pm.getComponentEnabledSetting(cn) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }.getOrDefault(false)
  }

  fun setEnabled(context: Context, enabled: Boolean): Boolean {
    return runCatching {
      val pm = context.packageManager
      val cn = ComponentName(context.packageName, ALIAS_CLASS)
      val state = if (enabled) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED
      } else {
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED
      }
      pm.setComponentEnabledSetting(cn, state, PackageManager.DONT_KILL_APP)
      true
    }.getOrDefault(false)
  }
}

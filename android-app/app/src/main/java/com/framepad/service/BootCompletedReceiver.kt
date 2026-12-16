package com.framepad.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Listens for device reboot and package upgrade events so background state can be re-evaluated cleanly
 * without violating Android 10+ background activity launch restrictions.
 */
class BootCompletedReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context?, intent: Intent?) {
    val action = intent?.action ?: return
    if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
      Log.i("FramePadBoot", "Received $action; FramePad ready")
    }
  }
}

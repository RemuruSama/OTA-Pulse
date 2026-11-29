package com.abhinav.otapulse.core.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.abhinav.otapulse.core.worker.SoftwareUpdateScheduler

class BootCompletedReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "BootCompletedReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED) {
            Log.d(TAG, "Device booted ($action), checking if auto software update check is enabled")
            SoftwareUpdateScheduler.enqueuePeriodicCheck(context)
        } else if (action == Intent.ACTION_LOCKED_BOOT_COMPLETED) {
            val userManager = context.getSystemService(android.os.UserManager::class.java)
            if (userManager?.isUserUnlocked == true) {
                Log.d(TAG, "Device unlocked during locked boot, scheduling periodic check")
                SoftwareUpdateScheduler.enqueuePeriodicCheck(context)
            } else {
                Log.d(TAG, "Skipping CE storage access during Direct Boot; waiting for ACTION_BOOT_COMPLETED")
            }
        }
    }
}


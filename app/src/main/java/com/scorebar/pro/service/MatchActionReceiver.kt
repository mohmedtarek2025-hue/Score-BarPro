package com.scorebar.pro.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.scorebar.pro.data.MatchRepository

class MatchActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_DISMISS_MATCH = "com.scorebar.pro.ACTION_DISMISS_MATCH"
        const val ACTION_REFRESH_NOW = "com.scorebar.pro.ACTION_REFRESH_NOW"
        const val ACTION_NEXT_MATCH = "com.scorebar.pro.ACTION_NEXT_MATCH"
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        when (intent?.action) {
            ACTION_DISMISS_MATCH -> MatchRepository.dismissActiveMatch()
            ACTION_REFRESH_NOW -> MatchRepository.refreshLiveFromInternet(silent = true)
            ACTION_NEXT_MATCH -> MatchRepository.cycleNextMatch()
        }
    }
}

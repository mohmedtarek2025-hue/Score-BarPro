package com.scorebar.pro.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.scorebar.pro.data.MatchRepository

class MatchActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_DISMISS_MATCH = "com.scorebar.pro.ACTION_DISMISS_MATCH"
        const val ACTION_SYNC_MINUTE = "com.scorebar.pro.ACTION_SYNC_MINUTE"
        const val ACTION_NEXT_MATCH = "com.scorebar.pro.ACTION_NEXT_MATCH"
        const val ACTION_TOGGLE_PAUSE = "com.scorebar.pro.ACTION_TOGGLE_PAUSE"
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        when (intent?.action) {
            ACTION_DISMISS_MATCH -> MatchRepository.dismissActiveMatch()
            ACTION_SYNC_MINUTE -> MatchRepository.bumpActiveMinute(1)
            ACTION_NEXT_MATCH -> MatchRepository.cycleNextMatch()
            ACTION_TOGGLE_PAUSE -> MatchRepository.togglePauseActiveMatch()
        }
    }
}

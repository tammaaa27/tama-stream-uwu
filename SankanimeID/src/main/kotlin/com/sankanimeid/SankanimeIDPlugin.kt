package com.sankanimeid

import android.content.Context
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class SankanimeIDPlugin : Plugin() {
    override fun load(context: Context) {
        registerMainAPI(SankanimeID())
    }
}

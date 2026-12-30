package com.tama.ylnime

import android.content.Context
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class YLnimePlugin : Plugin() {
    override fun load(context: Context) {
        registerMainAPI(YLnime())
    }
}

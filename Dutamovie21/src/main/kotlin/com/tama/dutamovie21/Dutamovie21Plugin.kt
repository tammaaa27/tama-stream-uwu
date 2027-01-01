package com.tama.dutamovie21

import android.content.Context
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class Dutamovie21Plugin : Plugin() {
    override fun load(context: Context) {
        registerMainAPI(Dutamovie21())
    }
}

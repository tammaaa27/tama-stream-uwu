package com.hexated

import com.lagradost.cloudstream3.*

class Pusatfilm : Gomov() {
    override var mainUrl = "https://new3.pusatfilm21info.com"
    override var name = "Pusat Film"
    override val mainPage = mainPageOf(
        "movie?sort=latest" to "Film Terbaru",
        "series?sort=release" to "Serial TV Terbaru"
    )
}

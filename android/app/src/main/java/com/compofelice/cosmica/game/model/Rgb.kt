package com.compofelice.cosmica.game.model

/** An sRGB colour as 0…1 components (SwiftUI `Color(red:green:blue:)`). UI converts with `Color(r, g, b)`. */
data class Rgb(val red: Double, val green: Double, val blue: Double) {
    companion object {
        val white = Rgb(1.0, 1.0, 1.0)
    }
}

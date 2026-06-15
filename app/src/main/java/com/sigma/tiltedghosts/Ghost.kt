package com.sigma.tiltedghosts

data class Ghost(
    var x: Float,
    var y: Float,
    var direction: Direction,
    var speed: Float = 140f
)
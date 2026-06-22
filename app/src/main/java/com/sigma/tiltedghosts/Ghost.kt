package com.sigma.tiltedghosts

data class Ghost(
    var x: Float,
    var y: Float,
    var direction: Direction,
    var speed: Float = 70f,
    var decisionTimer: Float = 0f
)
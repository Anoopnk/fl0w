package tv.flow.game.sim

/** Shared helpers of the simulation tests. */
internal val DT: Float = Tuning.STEP

/** Runs the game from the controls screen to the selection pool: OK, then the logo food in front of the mouth. */
internal fun Game.toPool(input: InputState = InputState()) {
    input.pressOk = true
    update(DT, input)
    input.pressOk = false
    check(state == GameState.LOGO) { "expected LOGO, got $state" }
    val f = playerPlane.food[0]
    f.x = player.head.x
    f.y = player.head.y - 10f
    var n = 0
    while (state != GameState.POOL && n++ < 60) update(DT, input)
    check(state == GameState.POOL) { "expected POOL, got $state" }
}

/** Eats the pool's red travel food and waits until the first level is being played. */
internal fun Game.toPlay(input: InputState = InputState()) {
    check(state == GameState.POOL) { "toPlay starts in POOL, got $state" }
    val f = playerPlane.food.first { it.type == FoodType.RED }
    f.x = player.head.x
    f.y = player.head.y - 10f
    var n = 0
    while (state != GameState.PLAY && n++ < 300) update(DT, input)
    check(state == GameState.PLAY) { "expected PLAY, got $state" }
}

/** Puts a piece of food of that type on the player's plane right in front of the mouth. */
internal fun Game.offer(type: FoodType): Food {
    val f = playerPlane.food.first { it.type == type }
    f.x = player.head.x
    f.y = player.head.y - 5f
    return f
}

internal fun Game.step(n: Int, input: InputState = InputState()) {
    for (i in 0 until n) update(DT, input)
}

/** Runs `steps` steps with the given steering and button. */
internal fun Game.steer(steps: Int, ax: Float, ay: Float, boost: Boolean = false): InputState {
    val input = InputState()
    input.aimX = ax
    input.aimY = ay
    input.boost = boost
    for (i in 0 until steps) update(DT, input)
    return input
}

internal fun finite(v: Float): Boolean = !v.isNaN() && !v.isInfinite()

/** True when every coordinate and radius of the creature is a finite number. */
internal fun Organism.isFinite(): Boolean {
    if (!finite(angle) || !finite(speed) || !finite(wavePhase) || !finite(mouthOpen)) return false
    if (dotsInTransit < 0 || evolutionsInTransit < 0 || !finite(puff)) return false
    for (s in segments) {
        if (!finite(s.x) || !finite(s.y) || !finite(s.r) || !finite(s.dir)) return false
        if (s.dots < 0 || s.r <= 0f) return false
    }
    return true
}

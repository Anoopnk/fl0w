package tv.flow.game.sim

import kotlin.math.abs

/** One step of a plane: its creatures, the player when it is here, food, bites and digestion. */
internal fun Game.simulatePlane(plane: Plane, withPlayer: Boolean, playerBites: Boolean, dt: Float, input: InputState) {
    val list = plane.creatures
    for (i in list.indices) tickOrganism(list[i], dt)
    think(plane, withPlayer, dt)
    for (i in list.indices) {
        val c = list[i]
        if (c.alive) c.move(dt, c.aimX, c.aimY, c.speedMul)
    }
    if (withPlayer) {
        val p = player
        tickOrganism(p, dt)
        playerAbility(input)
        if (p.spinning) spinPull(plane, dt)
        p.move(dt, input.aimX, input.aimY, if (p.status == Status.HURT) Tuning.FLEE_SPEED else 1f)
    }
    stepFood(plane, withPlayer, dt)
    puffery(plane, withPlayer, dt)
    resolveBites(plane, withPlayer, playerBites)
    for (i in list.indices) digest(list[i], plane, dt)
    if (withPlayer) digest(player, plane, dt)
    sweepDead(plane, withPlayer)
    maintainPlane(plane, dt)
}

/** The player's plane and the one below it are simulated, then the camera and the stack of planes follow. */
private fun Game.stepWorld(dt: Float, input: InputState, playerBites: Boolean) {
    simulatePlane(playerPlane, true, playerBites, dt, input)
    val below = planeBelow()
    if (below != null) simulatePlane(below, false, false, dt, input)
    followCamera(dt)
    stepDolly(dt)
    refreshPlanes()
}

/** The plane half a level or a level under the player's; null on the last level. */
internal fun Game.planeBelow(): Plane? {
    var best: Plane? = null
    for (i in allPlanes.indices) {
        val p = allPlanes[i]
        if (p.depth > playerPlane.depth && (best == null || p.depth < best.depth)) best = p
    }
    return best
}

internal fun Game.levelPlane(level: Int): Plane {
    for (i in allPlanes.indices) if (allPlanes[i].levelIndex == level) return allPlanes[i]
    return playerPlane
}

/**
 * Keeps `planes` holding every plane within one level of the camera, deepest first, and always
 * the player's plane. A level plane is populated from its `LevelSpec` when it first shows up.
 */
internal fun Game.refreshPlanes() {
    var changed = planesDirty
    planesDirty = false
    for (i in allPlanes.indices) {
        val p = allPlanes[i]
        val inside = p === playerPlane || abs(p.depth - cameraDepth) <= 1.0001f
        if (inside != p.inView) {
            p.inView = inside
            changed = true
        }
    }
    val list = planeList
    if (changed) {
        list.clear()
        for (i in allPlanes.indices) if (allPlanes[i].inView) list.add(allPlanes[i])
        for (i in 1 until list.size) {
            val p = list[i]
            var j = i - 1
            while (j >= 0 && list[j].depth < p.depth) {
                list[j + 1] = list[j]
                j--
            }
            list[j + 1] = p
        }
    }
    for (i in list.indices) {
        val p = list[i]
        if (!p.populated && p.spec != null) populatePlane(p)
    }
}

/** Back, a long time without input, or `pause()`: the creature rises half a level to an empty plane. */
internal fun Game.enterPause() {
    val k = depth
    val p = player
    val level = levelPlane(k)
    val pause = Plane(k - 0.5f, -1, level.waterTop, level.waterBottom)
    pause.isPause = true
    pause.foodList.add(makeFood(FoodType.RED, p.head.x - Tuning.PAUSE_FOOD_SIDE, p.head.y - Tuning.PAUSE_FOOD_UP, 0))
    pause.foodList.add(makeFood(FoodType.BLUE, p.head.x + Tuning.PAUSE_FOOD_SIDE, p.head.y - Tuning.PAUSE_FOOD_UP, 0))
    allPlanes.add(pause)
    setPlayerPlane(pause)
    raise(GameEvent.Rise(p.head.x, p.head.y, k, k))
    dolly(k - 0.5f, Tuning.RISE_TIME)
    enter(GameState.PAUSE)
}

internal fun Game.removePausePlane() {
    for (i in allPlanes.indices) {
        val p = allPlanes[i]
        if (p.isPause) {
            allPlanes.removeAt(i)
            planesDirty = true
            return
        }
    }
}

/** Enters `LEVEL_CHANGE`; the player steers, cannot bite, and is immune until it has arrived. */
internal fun Game.startLevelChange(duration: Float) {
    stateTimer = 0f
    player.invulnerable = duration + Tuning.ARRIVE_IMMUNITY
    enter(GameState.LEVEL_CHANGE)
}

/** Back or the red food on the pause plane: down to the level the creature came from. */
internal fun Game.returnToLevel() {
    val k = depth
    raise(GameEvent.Dive(player.head.x, player.head.y, k, k))
    removePausePlane()
    setPlayerPlane(levelPlane(k))
    dolly(k.toFloat(), Tuning.DIVE_TIME)
    startLevelChange(Tuning.DIVE_TIME)
}

/** Red travel food dives one level, blue travel food rises one level; the player keeps its place. */
internal fun Game.changeLevel(to: Int) {
    val p = player
    val from = depth
    if (to > from) raise(GameEvent.Dive(p.head.x, p.head.y, from, to))
    else raise(GameEvent.Rise(p.head.x, p.head.y, from, to))
    setDepth(to)
    setPlayerPlane(levelPlane(to))
    val duration = if (to > from) Tuning.DIVE_TIME else Tuning.RISE_TIME
    dolly(to.toFloat(), duration)
    startLevelChange(duration)
}

/** The player's last circle went dim: retreat one level up with one circle back, keeping its size. */
internal fun Game.defeat() {
    val p = player
    raise(GameEvent.PlayerDefeated(p.head.x, p.head.y))
    if (depth > 0) {
        raise(GameEvent.Rise(p.head.x, p.head.y, depth, depth - 1))
        setDepth(depth - 1)
        setPlayerPlane(levelPlane(depth))
        dolly(depth.toFloat(), Tuning.RISE_TIME)
    }
    var lit = false
    if (p.head.hasCircle) {
        p.head.circleLit = true
        lit = true
    }
    if (!lit) {
        for (i in p.segments.indices) if (p.segments[i].hasCircle) {
            p.segments[i].circleLit = true
            break
        }
    }
    if (p.kind == CreatureKind.PREDATOR && p.segments.size > Tuning.PREDATOR_MIN_SEGMENTS) p.removeLastSegment()
    p.invulnerable = Tuning.REVIVE_IMMUNITY
    stateTimer = 0f
    enter(GameState.HURT)
}

internal fun Game.stepPlay(dt: Float, input: InputState) {
    if (input.pressBack) {
        enterPause()
        return
    }
    // Only a step without steering and without the button counts: a direction held is input.
    val idleNow = !input.boost && input.aimX * input.aimX + input.aimY * input.aimY < Tuning.STILL * Tuning.STILL
    idleTime = if (idleNow) idleTime + dt else 0f
    stepWorld(dt, input, true)
    when (pendingFood) {
        FoodType.RED -> if (depth < lastLevel) changeLevel(depth + 1)
        FoodType.BLUE -> if (depth > 0) changeLevel(depth - 1)
        FoodType.BALL -> completeCampaign()
        else -> Unit
    }
    pendingFood = null
    if (state != GameState.PLAY) return
    if (player.circles() > 0 && player.litCircles() == 0) defeat()
    else if (idleTime >= Tuning.IDLE_PAUSE) enterPause()
}

internal fun Game.stepPause(dt: Float, input: InputState) {
    if (input.pressBack) {
        returnToLevel()
        return
    }
    stepWorld(dt, input, true)
    when (pendingFood) {
        FoodType.RED -> returnToLevel()
        FoodType.BLUE -> poolFromPause()
        else -> Unit
    }
    pendingFood = null
}

internal fun Game.stepLevelChange(dt: Float, input: InputState) {
    stateTimer += dt
    stepWorld(dt, input, false)
    if (state == GameState.LEVEL_CHANGE && stateTimer >= camDuration) {
        player.invulnerable = Tuning.ARRIVE_IMMUNITY
        enter(GameState.PLAY)
    }
}

internal fun Game.stepHurt(dt: Float, input: InputState) {
    stateTimer += dt
    stepWorld(dt, input, false)
    if (stateTimer >= Tuning.HURT_STATE_TIME) enter(GameState.PLAY)
}

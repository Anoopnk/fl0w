package tv.flow.game.sim

import kotlin.math.cos
import kotlin.math.sin

/** The controls screen: OK goes on, Back asks the platform to leave. Nothing is simulated. */
internal fun Game.stepControls(input: InputState) {
    if (input.pressOk) enterLogo()
    else if (input.pressBack) requestExit()
}

/** A small fish at (0, 300) facing up and one basic food at (0, 20), on one plane at depth −1. */
internal fun Game.enterLogo() {
    val plane = menuPlane()
    plane.foodList.add(makeFood(FoodType.BASIC, 0f, Tuning.LOGO_FOOD_Y, 3))
    allPlanes.clear()
    allPlanes.add(plane)
    setCampaign(CreatureKind.SNAKE)
    setPlayer(freshPlayer(nextId++, CreatureKind.SNAKE, 0f, Tuning.LOGO_PLAYER_Y, -HALF_PI), plane)
    setDepth(-1)
    jumpCameraTo(-1f)
    snapCamera()
    enter(GameState.LOGO)
}

internal fun Game.stepLogo(dt: Float, input: InputState) {
    if (input.pressBack) {
        requestExit()
        return
    }
    val plane = playerPlane
    simulatePlane(plane, true, true, dt, input)
    followCamera(dt)
    refreshPlanes()
    if (plane.food.isEmpty()) enterPool(true)
}

/**
 * The selection pool, on one plane at depth −1: the current creature at (0, 120), an egg per
 * unlocked creature on an arc above it, and a red travel food. A creature coming back from a
 * pause plane keeps the body it has; otherwise the player is the current creature, fresh.
 */
internal fun Game.enterPool(fresh: Boolean) {
    val plane = menuPlane()
    val p = if (fresh) freshPlayer(nextId++, campaign, 0f, Tuning.POOL_PLAYER_Y, -HALF_PI) else player
    if (!fresh) {
        p.placeStraight(0f, Tuning.POOL_PLAYER_Y)
        p.speed = 0f
        p.status = Status.NORMAL
        p.statusTime = 0f
        p.abilityTime = 0f
        p.cloaked = false
        p.boostHeld = false
    }
    val n = unlocked.size
    for (i in 0 until n) {
        val a = (i - (n - 1) / 2f) * Tuning.POOL_EGG_SPREAD
        plane.eggList.add(
            Egg(unlocked[i], p.head.x + sin(a) * Tuning.POOL_EGG_DISTANCE, p.head.y - cos(a) * Tuning.POOL_EGG_DISTANCE)
        )
    }
    plane.foodList.add(makeFood(FoodType.RED, 0f, Tuning.POOL_RED_Y, 0))
    allPlanes.clear()
    allPlanes.add(plane)
    setPlayer(p, plane)
    setDepth(-1)
    jumpCameraTo(-1f)
    snapCamera()
    enter(GameState.POOL)
}

/** Eating an egg hatches that creature in the same place; eating the red food starts its first level. */
internal fun Game.stepPool(dt: Float, input: InputState) {
    if (input.pressBack) {
        requestExit()
        return
    }
    val plane = playerPlane
    simulatePlane(plane, true, true, dt, input)
    val eggs = plane.eggList
    val h = player.head
    var i = 0
    while (i < eggs.size) {
        val e = eggs[i]
        if (dist(h.x, h.y, e.x, e.y) <= player.mouthRadius) {
            eggs.removeAt(i)
            hatch(e.kind, e.x, e.y)
            break
        } else {
            i++
        }
    }
    followCamera(dt)
    refreshPlanes()
    if (pendingFood == FoodType.RED) startCampaign()
    pendingFood = null
}

internal fun Game.hatch(kind: CreatureKind, x: Float, y: Float) {
    setPlayer(freshPlayer(nextId++, kind, x, y, player.angle), playerPlane)
    setCampaign(kind)
    raise(GameEvent.Hatch(x, y, kind))
}

/** Leaves the pool for the first level of the current creature's campaign. */
internal fun Game.startCampaign() {
    val p = player
    raise(GameEvent.GameStart(p.head.x, p.head.y, campaign))
    lastLevel = Campaigns.levels(campaign).size - 1
    allPlanes.clear()
    allPlanes.addAll(campaignPlanes(campaign))
    setDepth(0)
    setPlayerPlane(levelPlane(0))
    raise(GameEvent.Dive(p.head.x, p.head.y, -1, 0))
    dolly(0f, Tuning.DIVE_TIME)
    startLevelChange(Tuning.DIVE_TIME)
}

/** The blue food on a pause plane: up to the selection pool, keeping the creature. */
internal fun Game.poolFromPause() {
    raise(GameEvent.Rise(player.head.x, player.head.y, depth, -1))
    removePausePlane()
    enterPool(false)
}

/** The game-complete ball ends the campaign. */
internal fun Game.completeCampaign() {
    raise(GameEvent.CampaignComplete(player.head.x, player.head.y))
    stateTimer = 0f
    enter(GameState.COMPLETE)
}

/** The creature is left on its level, which carries on without it, until the next creature hatches. */
internal fun Game.stepComplete(dt: Float, input: InputState) {
    stateTimer += dt
    simulatePlane(playerPlane, false, false, dt, input)
    followCamera(dt)
    refreshPlanes()
    if (stateTimer >= Tuning.COMPLETE_TIME) finishCampaign()
}

/** Unlocks and hatches the next creature of the unlock order, at most all six; the credits end on the Credit Snake. */
internal fun Game.finishCampaign() {
    if (campaign == CreatureKind.CREDIT_SNAKE) {
        finishCredits()
        setCampaign(CreatureKind.CREDIT_SNAKE)
        enterPool(true)
        return
    }
    val order = Campaigns.order
    val next = unlocked.size
    if (next < order.size && next < 6) unlockedList.add(order[next])
    val kind = unlocked[unlocked.size - 1]
    setCampaign(kind)
    enterPool(true)
    raise(GameEvent.Hatch(player.head.x, player.head.y, kind))
}

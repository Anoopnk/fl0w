package tv.flow.game.sim

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** The planes of a campaign. Each level's top colour lies between the campaign's first and last, by level number. */
internal fun campaignPlanes(kind: CreatureKind): ArrayList<Plane> {
    val levels = Campaigns.levels(kind)
    val out = ArrayList<Plane>(levels.size)
    for (k in levels.indices) {
        val t = if (levels.size > 1) k.toFloat() / (levels.size - 1) else 1f
        val top = mixColor(Campaigns.waterTop(kind), Campaigns.waterBottom(kind), t)
        val plane = Plane(k.toFloat(), k, top, darken(top, 0.8f))
        plane.spec = levels[k]
        out.add(plane)
    }
    return out
}

/** A plane at depth −1 in the colour of the logo and pool screens. */
internal fun menuPlane(): Plane = Plane(-1f, -1, Campaigns.menuWater, darken(Campaigns.menuWater, 0.75f))

/** Fills a level plane from its `LevelSpec`; creatures and food are placed around the camera. */
internal fun Game.populatePlane(plane: Plane) {
    val spec = plane.spec ?: return
    val last = plane.levelIndex >= lastLevel
    val creatures = plane.creatureList
    for (g in spec.groups) {
        for (k in 0 until g.count) {
            spawnPoint(Tuning.CREATURE_NEAR, Tuning.CREATURE_FAR, true)
            creatures.add(
                computerCreature(
                    nextId++, g.kind, g.size, g.chases, g.harmless,
                    near.x, near.y, rng.range(0f, TWO_PI),
                )
            )
        }
    }
    plane.fleeingFood = spec.fleeingFood
    for (i in 0 until spec.basicFood) spawnFood(plane, FoodType.BASIC)
    for (i in 0 until spec.evolutionFood) spawnFood(plane, FoodType.EVOLUTION)
    for (i in 0 until spec.flowers) spawnFood(plane, FoodType.FLOWER)
    if (plane.levelIndex > 0) spawnTravel(plane, FoodType.BLUE)
    if (!last) spawnTravel(plane, FoodType.RED)
    if (last) plane.foodList.add(makeFood(FoodType.BALL, 0f, 0f, 0))
    plane.creditLines = spec.creditLines
    for (i in 0 until spec.creditLines) {
        val f = makeFood(FoodType.CREDIT, Tuning.CREDIT_X, (i - 1.5f) * Tuning.CREDIT_LINE_GAP, 0)
        f.line = i
        plane.foodList.add(f)
    }
    plane.populated = true
    plane.spawnTimer = Tuning.FOOD_RESPAWN
}

/**
 * Puts a point into `near`: a random direction and a distance from the camera between
 * `nearDistance` and `farDistance`, taking care to stay off the screen. If no such spot is
 * found in eight draws, the point goes beside the view (for creatures and food) or above or
 * below it (for travel food, whose distance then stays within its range).
 */
internal fun Game.spawnPoint(nearDistance: Float, farDistance: Float, sideways: Boolean) {
    var tries = 0
    while (true) {
        val a = rng.range(0f, TWO_PI)
        val d = nearDistance + (farDistance - nearDistance) * sqrt(rng.nextFloat())
        near.x = camera.x + cos(a) * d
        near.y = camera.y + sin(a) * d
        if (!onScreen(near.x, near.y) || tries >= 8) break
        tries++
    }
    if (onScreen(near.x, near.y)) {
        val up = near.y < camera.y
        val right = near.x >= camera.x
        if (sideways) {
            near.x = camera.x + (if (right) 1f else -1f) * (Tuning.VIEW_HALF_W + Tuning.FOOD_MARGIN)
            near.y = camera.y
        } else {
            var d = dist(near.x, near.y, camera.x, camera.y)
            if (d < Tuning.VIEW_HALF_H + Tuning.FOOD_MARGIN + 60f) d = Tuning.VIEW_HALF_H + Tuning.FOOD_MARGIN + 60f
            near.x = camera.x
            near.y = camera.y + (if (up) -1f else 1f) * d
        }
    }
}

/** A piece of food anywhere within range of the camera, outside the view when a spot can be found. */
internal fun Game.spawnFood(plane: Plane, type: FoodType) {
    spawnPoint(0f, Tuning.FOOD_RANGE, true)
    val x = near.x
    val y = near.y
    val f = makeFood(type, x, y, if (type == FoodType.BASIC) rng.drawDots() else 0)
    f.heading = rng.range(0f, TWO_PI)
    plane.foodList.add(f)
}

/** A travel cell some way out from the camera, outside the view when a spot can be found. */
internal fun Game.spawnTravel(plane: Plane, type: FoodType, near: Float = Tuning.TRAVEL_NEAR, far: Float = Tuning.TRAVEL_FAR) {
    spawnPoint(near, far, false)
    val f = makeFood(type, this.near.x, this.near.y, 0)
    f.heading = rng.range(0f, TWO_PI)
    plane.foodList.add(f)
}

private fun Game.onScreen(x: Float, y: Float): Boolean =
    abs(x - camera.x) < Tuning.VIEW_HALF_W + Tuning.FOOD_MARGIN && abs(y - camera.y) < Tuning.VIEW_HALF_H + Tuning.FOOD_MARGIN

/**
 * Keeps a level's basic food up to its count, drops food that drifted far away, and places
 * travel food again: the one that drifted out of reach, and the one that was eaten. A plane
 * that is not populated from its `LevelSpec` only gets the first two parts.
 */
internal fun Game.maintainPlane(plane: Plane, dt: Float) {
    val list = plane.foodList
    val spec = plane.spec
    var basic = 0
    var hasRed = false
    var hasBlue = false
    var i = 0
    while (i < list.size) {
        val f = list[i]
        if (f.isFixed()) {
            i++
        } else if (f.isTravel()) {
            if (dist(f.x, f.y, camera.x, camera.y) > Tuning.FOOD_RANGE) {
                list.removeAt(i)
                spawnTravel(plane, f.type, Tuning.TRAVEL_RE_NEAR, Tuning.TRAVEL_RE_FAR)
            } else {
                if (f.type == FoodType.RED) hasRed = true else hasBlue = true
                i++
            }
        } else if (spec != null && dist(f.x, f.y, camera.x, camera.y) > Tuning.FOOD_FAR) {
            list.removeAt(i)
        } else {
            if (f.type == FoodType.BASIC) basic++
            i++
        }
    }
    if (!plane.populated || spec == null) return
    if (!hasBlue && plane.levelIndex > 0) spawnTravel(plane, FoodType.BLUE)
    if (!hasRed && plane.levelIndex < lastLevel) spawnTravel(plane, FoodType.RED)
    plane.spawnTimer -= dt
    if (plane.spawnTimer <= 0f) {
        plane.spawnTimer = Tuning.FOOD_RESPAWN
        if (basic < spec.basicFood) spawnFood(plane, FoodType.BASIC)
    }
}

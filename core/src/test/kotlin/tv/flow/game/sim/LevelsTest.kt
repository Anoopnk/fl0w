package tv.flow.game.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class LevelsTest {
    private val camX = 300f
    private val camY = -200f

    /** A game whose camera is off the origin and whose `lastLevel` fits the campaign. */
    private fun gameFor(kind: CreatureKind, seed: Long = 1L): Game = Game(seed).also {
        it.lastLevel = Campaigns.levels(kind).size - 1
        it.camera.x = camX
        it.camera.y = camY
    }

    private fun Plane.count(type: FoodType): Int = food.count { it.type == type }

    private fun offScreen(x: Float, y: Float): Boolean =
        abs(x - camX) >= Tuning.VIEW_HALF_W + Tuning.FOOD_MARGIN - 1e-2f || abs(y - camY) >= Tuning.VIEW_HALF_H + Tuning.FOOD_MARGIN - 1e-2f

    @Test
    fun theFirstLevelHasFoodAndARedCellButNoBlueOne() {
        val g = gameFor(CreatureKind.SNAKE)
        val plane = campaignPlanes(CreatureKind.SNAKE)[0]
        g.populatePlane(plane)
        assertTrue(plane.creatures.isEmpty())
        assertEquals(10, plane.count(FoodType.BASIC))
        assertEquals(0, plane.count(FoodType.EVOLUTION))
        assertEquals(0, plane.count(FoodType.FLOWER))
        assertEquals(1, plane.count(FoodType.RED))
        assertEquals(0, plane.count(FoodType.BLUE))
        assertEquals(0, plane.count(FoodType.BALL))
        assertEquals(0, plane.count(FoodType.CREDIT))
        assertTrue(plane.food.all { it.type != FoodType.BASIC || it.dots in 1..5 })
        assertTrue(plane.populated)
    }

    @Test
    fun aLevelHoldsTheCreaturesOfItsGroups() {
        val g = gameFor(CreatureKind.SNAKE)
        val plane = campaignPlanes(CreatureKind.SNAKE)[1]
        g.populatePlane(plane)
        assertEquals(2, plane.creatures.size)
        for (c in plane.creatures) {
            assertEquals(CreatureKind.SNAKE, c.kind)
            assertEquals(Size.SMALL.scale, c.scale, 0f)
            assertEquals(6, c.segments.size)
            assertFalse(c.chases || c.harmless || c.isPlayer)
        }
        assertEquals(1, plane.count(FoodType.RED))
        assertEquals(1, plane.count(FoodType.BLUE))
        val boss = campaignPlanes(CreatureKind.SNAKE)[10]
        g.populatePlane(boss)
        assertEquals(1, boss.creatures.size)
        val snake = boss.creatures[0]
        assertTrue(snake.chases)
        assertEquals(Size.EXTRA_LARGE.scale, snake.scale, 0f)
        assertEquals(48, snake.segments.size)
        assertEquals(6, snake.litCircles())
        assertEquals(4, boss.count(FoodType.BASIC))
    }

    @Test
    fun theLastLevelHasTheBallTinyHarmlessCreaturesAndNoRedCell() {
        val g = gameFor(CreatureKind.SNAKE)
        val plane = campaignPlanes(CreatureKind.SNAKE)[15]
        g.populatePlane(plane)
        assertEquals(4, plane.creatures.size)
        for (c in plane.creatures) {
            assertEquals(CreatureKind.JELLYFISH, c.kind)
            assertEquals(Size.TINY.scale, c.scale, 0f)
            assertTrue(c.harmless)
            assertFalse(c.chases)
        }
        assertEquals(0, plane.count(FoodType.RED))
        assertEquals(1, plane.count(FoodType.BLUE))
        assertEquals(1, plane.count(FoodType.BALL))
        val ball = plane.food.first { it.type == FoodType.BALL }
        assertEquals(0f, ball.x, 0f)
        assertEquals(0f, ball.y, 0f)
        assertEquals(Tuning.R_BALL, ball.r, 0f)
    }

    @Test
    fun everyLevelOfEveryCampaignMatchesItsSpec() {
        for (kind in listOf(CreatureKind.SNAKE, CreatureKind.JELLYFISH, CreatureKind.MANTA, CreatureKind.ELECTRIC_EEL, CreatureKind.PREDATOR, CreatureKind.CREDIT_SNAKE)) {
            val g = gameFor(kind, seed = 42L)
            val planes = campaignPlanes(kind)
            val levels = Campaigns.levels(kind)
            assertEquals(levels.size, planes.size)
            for (k in planes.indices) {
                val plane = planes[k]
                assertEquals(k.toFloat(), plane.depth, 0f)
                assertEquals(k, plane.levelIndex)
                g.populatePlane(plane)
                val spec = levels[k]
                val title = "${kind} level $k"
                assertEquals(title, spec.groups.sumOf { it.count }, plane.creatures.size)
                var i = 0
                for (group in spec.groups) {
                    for (n in 0 until group.count) {
                        val c = plane.creatures[i++]
                        assertEquals(title, group.kind, c.kind)
                        assertEquals(title, group.size.scale, c.scale, 0f)
                        assertEquals(title, group.chases, c.chases)
                        assertEquals(title, group.harmless, c.harmless)
                        assertEquals(title, group.size.scale, c.scale, 0f)
                    }
                }
                assertEquals(title, spec.basicFood, plane.count(FoodType.BASIC))
                assertEquals(title, spec.evolutionFood, plane.count(FoodType.EVOLUTION))
                assertEquals(title, spec.flowers, plane.count(FoodType.FLOWER))
                assertEquals(title, spec.fleeingFood, plane.fleeingFood)
                assertEquals(title, spec.creditLines, plane.creditLines)
                assertEquals(title, spec.creditLines, plane.count(FoodType.CREDIT))
                assertEquals(title, if (k > 0) 1 else 0, plane.count(FoodType.BLUE))
                assertEquals(title, if (k == levels.size - 1) 1 else 0, plane.count(FoodType.BALL))
                assertEquals(title, if (k < levels.size - 1) 1 else 0, plane.count(FoodType.RED))
                for (c in plane.creatures) {
                    assertTrue(title, c.isFinite())
                    val d = dist(c.head.x, c.head.y, camX, camY)
                    assertTrue("$title creature at $d", d >= Tuning.CREATURE_NEAR - 1f && d <= Tuning.CREATURE_FAR + 1f)
                    assertTrue("$title creature on screen", offScreen(c.head.x, c.head.y))
                }
                for (f in plane.food) {
                    if (f.isFixed()) continue
                    val d = dist(f.x, f.y, camX, camY)
                    assertTrue("$title food at $d", d <= Tuning.FOOD_RANGE + 1f)
                    assertTrue("$title food on screen", offScreen(f.x, f.y))
                    if (f.isTravel()) assertTrue("$title travel food at $d", d >= Tuning.TRAVEL_NEAR - 1f && d <= Tuning.TRAVEL_FAR + 1f)
                }
            }
        }
    }

    @Test
    fun creditCirclesSitBesideTheirLines() {
        val g = gameFor(CreatureKind.CREDIT_SNAKE)
        val planes = campaignPlanes(CreatureKind.CREDIT_SNAKE)
        assertEquals(7, planes.size)
        val plane = planes[0]
        g.populatePlane(plane)
        assertEquals(4, plane.creditLines)
        assertEquals(0, plane.count(FoodType.BASIC))
        val circles = plane.food.filter { it.type == FoodType.CREDIT }.sortedBy { it.line }
        assertEquals(4, circles.size)
        for (i in circles.indices) {
            assertEquals(i, circles[i].line)
            assertEquals(Tuning.CREDIT_X, circles[i].x, 0f)
            assertEquals((i - 1.5f) * Tuning.CREDIT_LINE_GAP, circles[i].y, 0f)
            assertEquals(Tuning.R_CREDIT, circles[i].r, 0f)
        }
        assertEquals(2, plane.creatures.size)
        assertTrue(plane.creatures.all { it.harmless && it.kind == CreatureKind.SNAKE })
    }

    @Test
    fun planeColoursRunFromTheCampaignsFirstToItsLastLevel() {
        val planes = campaignPlanes(CreatureKind.PREDATOR)
        assertEquals(16, planes.size)
        assertEquals(Campaigns.waterTop(CreatureKind.PREDATOR), planes[0].waterTop)
        assertEquals(Campaigns.waterBottom(CreatureKind.PREDATOR), planes[15].waterTop)
        assertEquals(mixColor(planes[0].waterTop, planes[15].waterTop, 8f / 15f), planes[8].waterTop)
        for (p in planes) assertEquals(darken(p.waterTop, 0.8f), p.waterBottom)
        val credits = campaignPlanes(CreatureKind.CREDIT_SNAKE)
        assertEquals(7, credits.size)
        assertEquals(Campaigns.waterTop(CreatureKind.CREDIT_SNAKE), credits[0].waterTop)
        assertEquals(Campaigns.waterBottom(CreatureKind.CREDIT_SNAKE), credits[6].waterTop)
        val menu = menuPlane()
        assertEquals(-1f, menu.depth, 0f)
        assertEquals(-1, menu.levelIndex)
        assertEquals(Campaigns.menuWater, menu.waterTop)
        assertEquals(darken(Campaigns.menuWater, 0.75f), menu.waterBottom)
    }

    @Test
    fun basicFoodIsKeptUpAndFarFoodIsRemoved() {
        val g = gameFor(CreatureKind.SNAKE)
        val plane = campaignPlanes(CreatureKind.SNAKE)[0]
        g.populatePlane(plane)
        var n = 0
        for (f in plane.foodList) {
            if (f.type == FoodType.BASIC && n < 4) {
                f.x = camX + 3000f
                n++
            }
        }
        g.maintainPlane(plane, DT)
        assertEquals(6, plane.count(FoodType.BASIC))
        for (i in 0 until 240) {
            g.maintainPlane(plane, DT)
            assertTrue(plane.count(FoodType.BASIC) <= 10)
        }
        assertEquals(10, plane.count(FoodType.BASIC))
    }

    @Test
    fun travelFoodThatDriftsAwayIsPlacedAgainWithinReach() {
        val g = gameFor(CreatureKind.SNAKE)
        val plane = campaignPlanes(CreatureKind.SNAKE)[1]
        g.populatePlane(plane)
        val red = plane.food.first { it.type == FoodType.RED }
        red.x = camX + 2000f
        red.y = camY
        g.maintainPlane(plane, DT)
        assertEquals(1, plane.count(FoodType.RED))
        val again = plane.food.first { it.type == FoodType.RED }
        val d = dist(again.x, again.y, camX, camY)
        assertTrue("placed at $d", d >= Tuning.TRAVEL_RE_NEAR - 1f && d <= Tuning.TRAVEL_RE_FAR + 1f)
        assertTrue(offScreen(again.x, again.y))
        assertEquals(1, plane.count(FoodType.BLUE))
    }

    @Test
    fun theSameSeedPopulatesAPlaneTheSameWay() {
        val a = gameFor(CreatureKind.MANTA, seed = 9L)
        val b = gameFor(CreatureKind.MANTA, seed = 9L)
        val pa = campaignPlanes(CreatureKind.MANTA)[2]
        val pb = campaignPlanes(CreatureKind.MANTA)[2]
        a.populatePlane(pa)
        b.populatePlane(pb)
        assertEquals(pa.creatures.size, pb.creatures.size)
        assertEquals(pa.food.size, pb.food.size)
        for (i in pa.creatures.indices) {
            assertEquals(pa.creatures[i].head.x, pb.creatures[i].head.x, 0f)
            assertEquals(pa.creatures[i].head.y, pb.creatures[i].head.y, 0f)
        }
        for (i in pa.food.indices) {
            assertEquals(pa.food[i].x, pb.food[i].x, 0f)
            assertEquals(pa.food[i].dots, pb.food[i].dots)
        }
    }
}

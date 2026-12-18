package tv.flow.game.sim

/** A fresh player of `kind` at (x, y) facing `heading`: a head and two body segments. */
internal fun freshPlayer(id: Int, kind: CreatureKind, x: Float, y: Float, heading: Float): Organism {
    val o = Organism(id, kind, true)
    val circles = if (kind == CreatureKind.CREDIT_SNAKE) 0 else 1
    o.build(1f, 1 + Tuning.START_BODY_SEGMENTS, circles, x, y, heading)
    return o
}

/** A computer creature as a level's `Group` describes it. */
internal fun computerCreature(
    id: Int, kind: CreatureKind, size: Size, chases: Boolean, harmless: Boolean,
    x: Float, y: Float, heading: Float,
): Organism {
    val o = Organism(id, kind, false)
    o.build(size.scale, Bestiary.segmentsOf(kind, size), Bestiary.circlesOf(size), x, y, heading)
    o.chases = chases
    o.harmless = harmless
    o.wanderHeading = wrapAngle(heading)
    return o
}

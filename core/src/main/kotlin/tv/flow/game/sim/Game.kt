package tv.flow.game.sim

class Game(seed: Long) {
    var state: GameState = GameState.CONTROLS
        private set
    /** Seconds spent in the current state; advances in every state. */
    var stateTime: Float = 0f
        private set
    /** The player's creature. */
    var campaign: CreatureKind = CreatureKind.SNAKE
        private set
    /** Campaign level, 0..15 (0..6 for the credits); −1 in the logo and pool. */
    var depth: Int = -1
        private set
    /** Where the camera looks, in planes: level k is k, the pause plane above it k − 0.5. Moves smoothly on a level change. */
    var cameraDepth: Float = -1f
        private set
    val camera: Camera = Camera()
    /** Every plane near the camera, deepest first. Always holds `playerPlane`. */
    val planes: List<Plane> = ArrayList()
    var playerPlane: Plane = menuPlane()
        private set
    var player: Organism = freshPlayer(0, CreatureKind.SNAKE, 0f, Tuning.LOGO_PLAYER_Y, -HALF_PI)
        private set
    /** Creatures available in the selection pool, in unlock order. */
    val unlocked: List<CreatureKind> = ArrayList()
    /** True after Back on the controls, logo or pool screen, until `acknowledgeExit()`. The platform finishes the activity. */
    var exitRequested: Boolean = false
        private set
    /** The credits have been played to their last ball. */
    var creditsSeen: Boolean = false
        private set

    // ---- state the simulation adds ----
    internal val rng = Rng(seed)
    internal val events = ArrayList<GameEvent>()
    internal val allPlanes = ArrayList<Plane>()
    internal val unlockedList: MutableList<CreatureKind> get() = unlocked as MutableList<CreatureKind>
    internal val planeList: MutableList<Plane> get() = planes as MutableList<Plane>
    internal val target = Target()
    internal val near = Near()
    internal var nextId = 1
    /** Travel food or the ball the player has just eaten; the step that follows acts on it. */
    internal var pendingFood: FoodType? = null
    internal var planesDirty = true
    internal var lastLevel = 0
    /** The camera's move between planes. */
    internal var camFrom = -1f
    internal var camTo = -1f
    internal var camTime = 0f
    internal var camDuration = 0f
    internal var camMoving = false
    /** Seconds spent in a timed state, or without any input while playing. */
    internal var stateTimer = 0f
    internal var idleTime = 0f

    init {
        unlockedList.add(CreatureKind.SNAKE)
        allPlanes.add(playerPlane)
        playerPlane.foodList.add(makeFood(FoodType.BASIC, 0f, Tuning.LOGO_FOOD_Y, 3))
        snapCamera()
        refreshPlanes()
    }

    /** Advance by one fixed step. */
    fun update(dt: Float, input: InputState) {
        stateTime += dt
        when (state) {
            GameState.CONTROLS -> stepControls(input)
            GameState.LOGO -> stepLogo(dt, input)
            GameState.POOL -> stepPool(dt, input)
            GameState.PLAY -> stepPlay(dt, input)
            GameState.PAUSE -> stepPause(dt, input)
            GameState.LEVEL_CHANGE -> stepLevelChange(dt, input)
            GameState.HURT -> stepHurt(dt, input)
            GameState.COMPLETE -> stepComplete(dt, input)
        }
        input.clearPresses()
    }

    /** Returns the events raised since the last call and clears them. */
    fun drainEvents(): List<GameEvent> {
        if (events.isEmpty()) return emptyList()
        val out = ArrayList<GameEvent>(events)
        events.clear()
        return out
    }

    /** While playing, retires the creature to the pause plane — the game's own pause. No effect otherwise. */
    fun pause() {
        if (state == GameState.PLAY) enterPause()
    }

    fun acknowledgeExit() {
        exitRequested = false
    }

    fun applySave(save: SaveData) {
        val most = minOf(6, Campaigns.order.size)
        val n = if (save.unlocked < 1) 1 else if (save.unlocked > most) most else save.unlocked
        unlockedList.clear()
        for (i in 0 until n) unlockedList.add(Campaigns.order[i])
        campaign = unlockedList[unlockedList.size - 1]
        creditsSeen = save.creditsSeen
    }

    fun toSave(): SaveData = SaveData(unlocked.size, creditsSeen)

    // ---- the only places that change a read-only property ----

    internal fun enter(next: GameState) {
        state = next
        stateTime = 0f
        stateTimer = 0f
        idleTime = 0f
        refreshPlanes()
    }

    internal fun setDepth(value: Int) {
        depth = value
    }

    internal fun setCampaign(value: CreatureKind) {
        campaign = value
    }

    internal fun setPlayer(value: Organism, plane: Plane) {
        player = value
        playerPlane = plane
        planesDirty = true
    }

    internal fun setPlayerPlane(plane: Plane) {
        playerPlane = plane
        planesDirty = true
    }

    internal fun requestExit() {
        exitRequested = true
    }

    internal fun finishCredits() {
        creditsSeen = true
    }

    internal fun raise(event: GameEvent) {
        events.add(event)
    }

    /** Starts moving the camera to another depth, over `duration` seconds. */
    internal fun dolly(to: Float, duration: Float) {
        camFrom = cameraDepth
        camTo = to
        camTime = 0f
        camDuration = duration
        camMoving = true
    }

    /** Puts the camera at a depth at once, ending any move. */
    internal fun jumpCameraTo(value: Float) {
        cameraDepth = value
        camMoving = false
    }

    /** Eases the camera along; a smoothstep from where it was to where it goes. */
    internal fun stepDolly(dt: Float) {
        if (!camMoving) return
        camTime += dt
        val t = if (camTime >= camDuration) 1f else camTime / camDuration
        cameraDepth = camFrom + (camTo - camFrom) * t * t * (3f - 2f * t)
        if (t >= 1f) camMoving = false
    }
}

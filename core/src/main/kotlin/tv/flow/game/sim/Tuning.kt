package tv.flow.game.sim

/** Every number of the simulation. World units are design pixels of a 1920×1080 frame. */
object Tuning {
    /** Fixed simulation step in seconds. */
    const val STEP = 1f / 60f

    // Bodies
    /** Segment radius at stage 0 for a creature of scale 1. */
    const val RADIUS = 28f
    /** Radius growth per evolution stage. */
    const val STAGE_GROWTH = 0.03f
    const val MAX_STAGE = 5
    /** Body segments beyond the head; the most a creature grows to. */
    const val MAX_BODY_SEGMENTS = 24
    const val START_BODY_SEGMENTS = 2
    const val CIRCLE_CAP = 8
    const val MANTA_CIRCLE_CAP = 3
    /** Distance between neighbouring segment centres, as a fraction of the sum of their radii. */
    const val LINK = 0.7f
    /** Most a link may bend relative to the one ahead of it, in radians. */
    const val MAX_BEND = 0.6f

    // Moving
    const val TURN = 4.7f
    const val SCALE_TURN_POWER = -0.3f
    const val SPEED = 2.4f
    const val SPEED_PER_SEGMENT = 3f
    const val SPEED_PER_STAGE = 6f
    const val STUN_TURN = 0.4f
    const val STUN_SPEED = 0.35f
    const val CLOAK_SPEED = 0.5f
    const val ANGRY_SPEED = 1.3f
    const val ANGRY_MOUTH = 1.4f
    const val SPIN_MOUTH = 1.6f
    const val BOOST_TURN = 0.75f
    const val SPEED_EASE = 6f
    const val BOOST_FALL = 1.5f
    const val RUSH_EASE = 12f
    const val WAVE = 0.55f
    /** Below this aim length a creature holds still and keeps its heading. */
    const val STILL = 0.05f
    const val MOUTH_EASE = 8f

    // Biting
    /** Reach of a bite target, in head radii. */
    const val REACH = 15f
    const val HURT_TIME = 3f
    const val FLEE_SPEED = 1.8f
    /** Dots a bite puts in transit. */
    const val CHARGE_DOTS = 2
    const val FLOWER_TIME = 12f
    const val FLOWER_BODY_SEGMENTS = 10
    const val DEATH_SPREAD = 160f

    // Digestion
    const val DIGEST_TIME = 0.25f
    const val DIGEST_FAST = 0.125f

    // Being defeated
    const val HURT_STATE_TIME = 1.5f
    const val REVIVE_IMMUNITY = 3f
    const val ARRIVE_IMMUNITY = 2f
    const val PREDATOR_MIN_SEGMENTS = 4

    // Abilities
    const val BOOST_ACCEL = 960f
    const val BOOST_MIN = 480f
    const val BOOST_MULT = 2.5f
    const val SPIN_TIME = 1.5f
    const val DIZZY_TIME = 1.5f
    const val SPIN_RANGE = 6f
    const val SPIN_FOOD_PULL = 300f
    const val SPIN_CREATURE_PULL = 200f
    const val RUSH_TIME = 1f
    const val RUSH_SPEED = 3f
    const val RUSH_TURN = 1f / 3f
    const val REGROW_TIME = 8f
    const val CLOAK_TIME = 5f
    const val STUN_TIME = 3f
    const val EEL_SPOTS = 6
    const val SPOT_RECHARGE = 6f
    const val LUNGE_TIME = 0.6f
    const val LUNGE_SPEED = 4f

    // Computer creatures
    const val WANDER_PACE = 0.35f
    const val WANDER_TURN = 1.5f
    /** Creatures further than this from the camera turn back. */
    const val LEASH = 1431f
    const val PUFFER_RANGE = 2.5f
    const val PUFFER_RISE = 5f
    const val PUFFER_FALL = 2.5f
    const val PUFFER_CALM = 2f
    const val SPIT_COUNT = 5

    // Planes and food
    const val VIEW_HALF_W = 960f
    const val VIEW_HALF_H = 540f
    /** Half-diagonal of the view. */
    const val VIEW_RADIUS = 1101f
    const val CREATURE_NEAR = 700f
    const val CREATURE_FAR = 1500f
    const val FOOD_RANGE = 1210f
    const val FOOD_FAR = 1980f
    const val FOOD_MARGIN = 60f
    const val TRAVEL_NEAR = 500f
    const val TRAVEL_FAR = 900f
    const val TRAVEL_RE_NEAR = 600f
    const val TRAVEL_RE_FAR = 900f
    const val FOOD_RESPAWN = 0.25f
    const val FOOD_THROW = 140f
    const val FOOD_DRIFT_TURN = 1f
    const val FOOD_FLEE_RANGE = 300f
    const val FOOD_FLEE_SPEED = 4f
    const val FOOD_DAMP = 3f
    const val R_BASIC = 8f
    const val R_PER_DOT = 3f
    const val R_EVOLUTION = 18f
    const val R_FLOWER = 22f
    const val R_TRAVEL = 24f
    const val R_BALL = 60f
    const val R_CREDIT = 20f
    const val CREDIT_X = 200f
    const val CREDIT_LINE_GAP = 170f

    // Screens and states
    const val IDLE_PAUSE = 12f
    const val DIVE_TIME = 1.2f
    const val RISE_TIME = 0.5f
    const val COMPLETE_TIME = 4f
    const val PAUSE_FOOD_UP = 260f
    const val PAUSE_FOOD_SIDE = 200f
    const val LOGO_PLAYER_Y = 300f
    const val LOGO_FOOD_Y = 20f
    const val POOL_PLAYER_Y = 120f
    const val POOL_EGG_DISTANCE = 320f
    const val POOL_EGG_SPREAD = 0.6f
    const val POOL_RED_Y = -420f

    // Camera
    const val CAMERA_EASE = 4f
    const val CAMERA_LOOKAHEAD = 0.12f
}

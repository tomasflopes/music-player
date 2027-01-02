package dev.tomasflopes.musicplayer.ui.components

internal enum class Ink { Ground, Mid, Light }

internal sealed interface MixShape {
    val ink: Ink
    val alpha: Float
    val stroke: Float?
    val round: Boolean
}

internal data class Dot(
    val x: Float,
    val y: Float,
    val radius: Float,
    override val ink: Ink,
    override val alpha: Float = 1f,
    override val stroke: Float? = null,
    override val round: Boolean = false,
) : MixShape

internal data class Tile(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val corner: Float,
    override val ink: Ink,
    override val alpha: Float = 1f,
    override val stroke: Float? = null,
    override val round: Boolean = false,
) : MixShape

internal data class Outline(
    val data: String,
    override val ink: Ink,
    override val alpha: Float = 1f,
    override val stroke: Float? = null,
    override val round: Boolean = false,
) : MixShape

internal val MixDrawings: Map<Int, List<MixShape>> =
    mapOf(
        1 to
            listOf(
                Dot(28f, 196f, 210f, Ink.Mid, stroke = 34f),
                Dot(28f, 196f, 155f, Ink.Mid, stroke = 26f),
                Dot(28f, 196f, 108f, Ink.Mid, stroke = 20f),
                Dot(28f, 196f, 68f, Ink.Light, stroke = 15f),
                Dot(28f, 196f, 34f, Ink.Light, stroke = 12f),
                Dot(28f, 196f, 10f, Ink.Light),
            ),
        2 to
            listOf(
                Outline("M2.0 150L8.0 110L14.0 150z", Ink.Mid),
                Outline("M2.0 156L8.0 170L14.0 156z", Ink.Mid, alpha = 0.45f),
                Outline("M17.5 150L23.5 58L29.5 150z", Ink.Mid),
                Outline("M17.5 156L23.5 188L29.5 156z", Ink.Mid, alpha = 0.45f),
                Outline("M33.0 150L39.0 92L45.0 150z", Ink.Mid),
                Outline("M33.0 156L39.0 176L45.0 156z", Ink.Mid, alpha = 0.45f),
                Outline("M48.5 150L54.5 18L60.5 150z", Ink.Mid),
                Outline("M48.5 156L54.5 202L60.5 156z", Ink.Mid, alpha = 0.45f),
                Outline("M64.0 150L70.0 76L76.0 150z", Ink.Mid),
                Outline("M64.0 156L70.0 182L76.0 156z", Ink.Mid, alpha = 0.45f),
                Outline("M79.5 150L85.5 -18L91.5 150z", Ink.Light),
                Outline("M79.5 156L85.5 215L91.5 156z", Ink.Mid, alpha = 0.45f),
                Outline("M95.0 150L101.0 54L107.0 150z", Ink.Mid),
                Outline("M95.0 156L101.0 190L107.0 156z", Ink.Mid, alpha = 0.45f),
                Outline("M110.5 150L116.5 0L122.5 150z", Ink.Light),
                Outline("M110.5 156L116.5 208L122.5 156z", Ink.Mid, alpha = 0.45f),
                Outline("M126.0 150L132.0 88L138.0 150z", Ink.Mid),
                Outline("M126.0 156L132.0 178L138.0 156z", Ink.Mid, alpha = 0.45f),
                Outline("M141.5 150L147.5 32L153.5 150z", Ink.Mid),
                Outline("M141.5 156L147.5 197L153.5 156z", Ink.Mid, alpha = 0.45f),
                Outline("M157.0 150L163.0 102L169.0 150z", Ink.Mid),
                Outline("M157.0 156L163.0 173L169.0 156z", Ink.Mid, alpha = 0.45f),
                Outline("M172.5 150L178.5 64L184.5 150z", Ink.Mid),
                Outline("M172.5 156L178.5 186L184.5 156z", Ink.Mid, alpha = 0.45f),
                Outline("M188.0 150L194.0 114L200.0 150z", Ink.Mid),
                Outline("M188.0 156L194.0 169L200.0 156z", Ink.Mid, alpha = 0.45f),
            ),
        3 to
            listOf(
                Outline("M-10 50C40 24 70 76 110 50S170 24 215 50V260H-10z", Ink.Mid, alpha = 0.35f),
                Outline("M-10 84C40 58 70 110 110 84S170 58 215 84V260H-10z", Ink.Light, alpha = 0.9f),
                Outline("M-10 118C40 92 70 144 110 118S170 92 215 118V260H-10z", Ink.Mid, alpha = 0.65f),
                Outline("M-10 152C40 126 70 178 110 152S170 126 215 152V260H-10z", Ink.Mid, alpha = 0.8f),
                Outline("M-10 186C40 160 70 212 110 186S170 160 215 186V260H-10z", Ink.Mid),
            ),
        4 to
            listOf(
                Outline("M40 112a60 60 0 0 1 120 0z", Ink.Light),
                Tile(40f, 120f, 120f, 8f, 1f, Ink.Mid),
                Tile(31f, 127f, 138f, 7f, 1f, Ink.Mid),
                Tile(22f, 136f, 156f, 6f, 1f, Ink.Mid),
                Tile(13f, 148f, 174f, 5f, 1f, Ink.Mid),
                Tile(4f, 161f, 192f, 4f, 1f, Ink.Mid),
                Tile(0f, 177f, 200f, 3f, 1f, Ink.Mid),
                Tile(0f, 195f, 200f, 2f, 1f, Ink.Mid),
                Tile(0f, 215f, 200f, 2f, 1f, Ink.Mid),
            ),
        5 to
            listOf(
                Outline("M52 -5V250", Ink.Mid, stroke = 2.5f),
                Outline("M76 -5V250", Ink.Mid, stroke = 2.5f),
                Outline("M100 -5C78 50 78 150 100 205", Ink.Light, alpha = 0.35f, stroke = 2f),
                Outline("M100 -5C89 50 89 150 100 205", Ink.Light, alpha = 0.6f, stroke = 2f),
                Outline("M100 -5C100 50 100 150 100 205", Ink.Light, stroke = 2f),
                Outline("M100 -5C111 50 111 150 100 205", Ink.Light, alpha = 0.6f, stroke = 2f),
                Outline("M100 -5C122 50 122 150 100 205", Ink.Light, alpha = 0.35f, stroke = 2f),
                Outline("M124 -5V250", Ink.Mid, stroke = 2.5f),
                Outline("M148 -5V250", Ink.Mid, stroke = 2.5f),
            ),
        6 to
            listOf(
                Tile(22f, 18f, 34f, 34f, 7f, Ink.Mid, alpha = 0.7f),
                Tile(62f, 18f, 34f, 34f, 7f, Ink.Light),
                Tile(102f, 18f, 34f, 34f, 7f, Ink.Mid, alpha = 0.7f),
                Tile(142f, 18f, 34f, 34f, 7f, Ink.Mid, alpha = 0.7f),
                Tile(22f, 58f, 34f, 34f, 7f, Ink.Mid, alpha = 0.7f),
                Tile(62f, 58f, 34f, 34f, 7f, Ink.Mid, alpha = 0.7f),
                Tile(102f, 58f, 34f, 34f, 7f, Ink.Light),
                Tile(142f, 58f, 34f, 34f, 7f, Ink.Mid, alpha = 0.7f),
                Tile(22f, 98f, 34f, 34f, 7f, Ink.Light),
                Tile(62f, 98f, 34f, 34f, 7f, Ink.Mid, alpha = 0.7f),
                Tile(102f, 98f, 34f, 34f, 7f, Ink.Mid, alpha = 0.7f),
                Tile(142f, 98f, 34f, 34f, 7f, Ink.Mid, alpha = 0.7f),
                Tile(22f, 138f, 34f, 34f, 7f, Ink.Mid, alpha = 0.7f),
                Tile(62f, 138f, 34f, 34f, 7f, Ink.Mid, alpha = 0.7f),
                Tile(102f, 138f, 34f, 34f, 7f, Ink.Mid, alpha = 0.7f),
                Tile(142f, 138f, 34f, 34f, 7f, Ink.Light),
            ),
        11 to
            listOf(
                Outline("M-30 190L40 10h26L-4 190z", Ink.Mid),
                Outline("M22 190L92 10h26L48 190z", Ink.Mid),
                Outline("M74 190L144 10h26L100 190z", Ink.Light),
                Outline("M126 190L196 10h26L152 190z", Ink.Mid),
                Outline("M178 190L248 10h26L204 190z", Ink.Mid),
            ),
        12 to
            listOf(
                Dot(100f, 98f, 62f, Ink.Mid),
                Dot(100f, 98f, 72f, Ink.Light, stroke = 3f),
                Outline("M70 -5V250", Ink.Light, stroke = 2f),
                Outline("M82 -5V250", Ink.Light, stroke = 2f),
                Outline("M94 -5V250", Ink.Light, stroke = 2f),
                Outline("M106 -5V250", Ink.Light, stroke = 2f),
                Outline("M118 -5V250", Ink.Light, stroke = 2f),
                Outline("M130 -5V250", Ink.Light, stroke = 2f),
            ),
        13 to
            listOf(
                Dot(38f, 92f, 50f, Ink.Mid, alpha = 0.5f),
                Dot(70f, 114f, 50f, Ink.Mid, alpha = 0.5f),
                Dot(102f, 92f, 50f, Ink.Light, alpha = 0.95f),
                Dot(134f, 114f, 50f, Ink.Mid, alpha = 0.5f),
                Dot(166f, 92f, 50f, Ink.Mid, alpha = 0.5f),
            ),
        14 to
            listOf(
                Dot(23f, 170f, 5f, Ink.Mid),
                Dot(23f, 150f, 7f, Ink.Light),
                Dot(45f, 170f, 5f, Ink.Mid),
                Dot(45f, 150f, 5f, Ink.Mid),
                Dot(45f, 130f, 7f, Ink.Light),
                Dot(67f, 170f, 5f, Ink.Mid),
                Dot(67f, 150f, 5f, Ink.Mid),
                Dot(67f, 130f, 5f, Ink.Mid),
                Dot(67f, 110f, 5f, Ink.Mid),
                Dot(67f, 90f, 7f, Ink.Light),
                Dot(89f, 170f, 5f, Ink.Mid),
                Dot(89f, 150f, 5f, Ink.Mid),
                Dot(89f, 130f, 5f, Ink.Mid),
                Dot(89f, 110f, 7f, Ink.Light),
                Dot(111f, 170f, 5f, Ink.Mid),
                Dot(111f, 150f, 5f, Ink.Mid),
                Dot(111f, 130f, 5f, Ink.Mid),
                Dot(111f, 110f, 5f, Ink.Mid),
                Dot(111f, 90f, 5f, Ink.Mid),
                Dot(111f, 70f, 5f, Ink.Mid),
                Dot(111f, 50f, 7f, Ink.Light),
                Dot(133f, 170f, 5f, Ink.Mid),
                Dot(133f, 150f, 5f, Ink.Mid),
                Dot(133f, 130f, 5f, Ink.Mid),
                Dot(133f, 110f, 5f, Ink.Mid),
                Dot(133f, 90f, 7f, Ink.Light),
                Dot(155f, 170f, 5f, Ink.Mid),
                Dot(155f, 150f, 5f, Ink.Mid),
                Dot(155f, 130f, 5f, Ink.Mid),
                Dot(155f, 110f, 5f, Ink.Mid),
                Dot(155f, 90f, 5f, Ink.Mid),
                Dot(155f, 70f, 5f, Ink.Mid),
                Dot(155f, 50f, 5f, Ink.Mid),
                Dot(155f, 30f, 7f, Ink.Light),
                Dot(177f, 170f, 5f, Ink.Mid),
                Dot(177f, 150f, 5f, Ink.Mid),
                Dot(177f, 130f, 5f, Ink.Mid),
                Dot(177f, 110f, 5f, Ink.Mid),
                Dot(177f, 90f, 5f, Ink.Mid),
                Dot(177f, 70f, 7f, Ink.Light),
            ),
        15 to
            listOf(
                Dot(150f, 92f, 100f, Ink.Mid, stroke = 2.5f),
                Dot(150f, 92f, 91f, Ink.Mid, stroke = 2.5f),
                Dot(150f, 92f, 82f, Ink.Mid, stroke = 2.5f),
                Dot(150f, 92f, 73f, Ink.Mid, stroke = 2.5f),
                Dot(150f, 92f, 64f, Ink.Mid, stroke = 2.5f),
                Dot(150f, 92f, 55f, Ink.Mid, stroke = 2.5f),
                Dot(150f, 92f, 46f, Ink.Mid, stroke = 2.5f),
                Dot(150f, 92f, 37f, Ink.Mid, stroke = 2.5f),
                Dot(150f, 92f, 26f, Ink.Light),
                Dot(150f, 92f, 5f, Ink.Ground),
            ),
        16 to
            listOf(
                Outline("M128 34a56 56 0 1 0 34 92a46 46 0 1 1-34-92z", Ink.Light),
                Dot(26f, 40f, 3f, Ink.Mid),
                Dot(52f, 86f, 3f, Ink.Mid),
                Dot(34f, 138f, 3f, Ink.Mid),
                Dot(176f, 48f, 3f, Ink.Mid),
                Dot(84f, 24f, 3f, Ink.Mid),
                Dot(70f, 160f, 3f, Ink.Mid),
                Dot(182f, 150f, 3f, Ink.Mid),
            ),
        17 to
            listOf(
                Outline("M158 96L182 96", Ink.Mid, stroke = 9f, round = true),
                Outline("M154 118L189 133", Ink.Mid, stroke = 9f, round = true),
                Outline("M141 137L158 154", Ink.Mid, stroke = 9f, round = true),
                Outline("M122 150L137 185", Ink.Mid, stroke = 9f, round = true),
                Outline("M100 154L100 178", Ink.Mid, stroke = 9f, round = true),
                Outline("M78 150L63 185", Ink.Mid, stroke = 9f, round = true),
                Outline("M59 137L42 154", Ink.Mid, stroke = 9f, round = true),
                Outline("M46 118L11 133", Ink.Mid, stroke = 9f, round = true),
                Outline("M42 96L18 96", Ink.Mid, stroke = 9f, round = true),
                Outline("M46 74L11 59", Ink.Mid, stroke = 9f, round = true),
                Outline("M59 55L42 38", Ink.Mid, stroke = 9f, round = true),
                Outline("M78 42L63 7", Ink.Mid, stroke = 9f, round = true),
                Outline("M100 38L100 14", Ink.Mid, stroke = 9f, round = true),
                Outline("M122 42L137 7", Ink.Mid, stroke = 9f, round = true),
                Outline("M141 55L158 38", Ink.Mid, stroke = 9f, round = true),
                Outline("M154 74L189 59", Ink.Mid, stroke = 9f, round = true),
                Dot(100f, 96f, 44f, Ink.Light),
            ),
        18 to
            listOf(
                Outline(
                    "M-6 160C14 20 54 20 74 160C90 66 120 66 136 160C148 104 166 104 178 160C186 134 194 134 206 160",
                    Ink.Mid,
                    stroke = 9f,
                    round = true,
                ),
                Dot(34f, 46f, 19f, Ink.Light),
            ),
    )

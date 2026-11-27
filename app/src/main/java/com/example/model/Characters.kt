package com.example.model

import androidx.compose.ui.graphics.Color

enum class HairStyle {
    SPIKED_SWEEP,
    NEAT_PART,
    CURLY_TOP,
    WAVY_FLOW,
    HIGH_FADE,
    BACKWARDS_CAP,
    TWIN_BRAIDS
}

enum class CharacterAccessory {
    NAVY_BACKPACK,
    GLASSES_SATCHEL,
    NECK_HEADPHONES,
    SLING_BAG,
    SPORTS_WRISTBANDS,
    BASEBALL_CAP,
    PASTEL_BACKPACK_CLIPS
}

data class CharacterProfile(
    val id: String,
    val displayName: String,
    val title: String,
    val bio: String,
    val favoriteSpot: String,
    val accentColor: Color,
    val skinColorRgb: FloatArray,
    val hairColorRgb: FloatArray,
    val shirtColorRgb: FloatArray,
    val secondaryColorRgb: FloatArray,
    val pantsColorRgb: FloatArray,
    val shoeColorRgb: FloatArray,
    val hairStyle: HairStyle,
    val accessory: CharacterAccessory
)

object SchoolCharacters {
    val ALL: List<CharacterProfile> = listOf(
        CharacterProfile(
            id = "tilak",
            displayName = "Tilak",
            title = "House Captain",
            bio = "Always first to the cricket pitch and ready to rally the squad.",
            favoriteSpot = "Cricket Ground",
            accentColor = Color(0xFFDC2626),
            skinColorRgb = floatArrayOf(0.84f, 0.64f, 0.49f),
            hairColorRgb = floatArrayOf(0.11f, 0.10f, 0.12f),
            shirtColorRgb = floatArrayOf(0.84f, 0.18f, 0.20f),
            secondaryColorRgb = floatArrayOf(0.96f, 0.74f, 0.18f),
            pantsColorRgb = floatArrayOf(0.16f, 0.20f, 0.30f),
            shoeColorRgb = floatArrayOf(0.95f, 0.95f, 0.97f),
            hairStyle = HairStyle.SPIKED_SWEEP,
            accessory = CharacterAccessory.NAVY_BACKPACK
        ),
        CharacterProfile(
            id = "shreedhar",
            displayName = "Shreedhar",
            title = "Quiz Whiz",
            bio = "Tops every classroom quiz and knows every book in the library.",
            favoriteSpot = "School Library",
            accentColor = Color(0xFF059669),
            skinColorRgb = floatArrayOf(0.79f, 0.59f, 0.44f),
            hairColorRgb = floatArrayOf(0.10f, 0.09f, 0.10f),
            shirtColorRgb = floatArrayOf(0.08f, 0.58f, 0.41f),
            secondaryColorRgb = floatArrayOf(0.94f, 0.95f, 0.90f),
            pantsColorRgb = floatArrayOf(0.24f, 0.23f, 0.21f),
            shoeColorRgb = floatArrayOf(0.32f, 0.22f, 0.15f),
            hairStyle = HairStyle.NEAT_PART,
            accessory = CharacterAccessory.GLASSES_SATCHEL
        ),
        CharacterProfile(
            id = "anuj",
            displayName = "Anuj",
            title = "Beatbox & Hoops",
            bio = "Never without his headphones; runs the campus basketball court.",
            favoriteSpot = "Basketball Court",
            accentColor = Color(0xFF2563EB),
            skinColorRgb = floatArrayOf(0.86f, 0.67f, 0.52f),
            hairColorRgb = floatArrayOf(0.15f, 0.12f, 0.10f),
            shirtColorRgb = floatArrayOf(0.16f, 0.40f, 0.92f),
            secondaryColorRgb = floatArrayOf(0.95f, 0.96f, 0.99f),
            pantsColorRgb = floatArrayOf(0.18f, 0.24f, 0.36f),
            shoeColorRgb = floatArrayOf(0.92f, 0.33f, 0.18f),
            hairStyle = HairStyle.CURLY_TOP,
            accessory = CharacterAccessory.NECK_HEADPHONES
        ),
        CharacterProfile(
            id = "chandan",
            displayName = "Chandan",
            title = "Canteen Regular",
            bio = "Knows the exact timing of fresh samosas and chills on the terrace.",
            favoriteSpot = "School Canteen",
            accentColor = Color(0xFFEA580C),
            skinColorRgb = floatArrayOf(0.81f, 0.61f, 0.45f),
            hairColorRgb = floatArrayOf(0.12f, 0.10f, 0.09f),
            shirtColorRgb = floatArrayOf(0.93f, 0.46f, 0.14f),
            secondaryColorRgb = floatArrayOf(0.98f, 0.89f, 0.72f),
            pantsColorRgb = floatArrayOf(0.20f, 0.28f, 0.42f),
            shoeColorRgb = floatArrayOf(0.22f, 0.22f, 0.25f),
            hairStyle = HairStyle.WAVY_FLOW,
            accessory = CharacterAccessory.SLING_BAG
        ),
        CharacterProfile(
            id = "yuvraj",
            displayName = "Yuvraj",
            title = "Sprint Star",
            bio = "Fastest runner on the playground track and football striker.",
            favoriteSpot = "Football Field",
            accentColor = Color(0xFF7C3AED),
            skinColorRgb = floatArrayOf(0.83f, 0.63f, 0.47f),
            hairColorRgb = floatArrayOf(0.09f, 0.09f, 0.11f),
            shirtColorRgb = floatArrayOf(0.49f, 0.24f, 0.90f),
            secondaryColorRgb = floatArrayOf(0.96f, 0.80f, 0.25f),
            pantsColorRgb = floatArrayOf(0.14f, 0.15f, 0.20f),
            shoeColorRgb = floatArrayOf(0.55f, 0.32f, 0.95f),
            hairStyle = HairStyle.HIGH_FADE,
            accessory = CharacterAccessory.SPORTS_WRISTBANDS
        ),
        CharacterProfile(
            id = "ayan",
            displayName = "Ayan",
            title = "Campus Explorer",
            bio = "Discovers every shortcut from the bus stop to the school rooftop.",
            favoriteSpot = "School Terrace",
            accentColor = Color(0xFF0891B2),
            skinColorRgb = floatArrayOf(0.87f, 0.69f, 0.54f),
            hairColorRgb = floatArrayOf(0.14f, 0.11f, 0.09f),
            shirtColorRgb = floatArrayOf(0.06f, 0.60f, 0.72f),
            secondaryColorRgb = floatArrayOf(0.98f, 0.98f, 0.98f),
            pantsColorRgb = floatArrayOf(0.25f, 0.27f, 0.31f),
            shoeColorRgb = floatArrayOf(0.10f, 0.75f, 0.82f),
            hairStyle = HairStyle.BACKWARDS_CAP,
            accessory = CharacterAccessory.BASEBALL_CAP
        ),
        CharacterProfile(
            id = "tejesvini",
            displayName = "Tejesvini",
            title = "Creative Leader",
            bio = "Organizes cultural fests, leads debates, and aces hide & seek.",
            favoriteSpot = "Main Courtyard",
            accentColor = Color(0xFFDB2777),
            skinColorRgb = floatArrayOf(0.88f, 0.70f, 0.56f),
            hairColorRgb = floatArrayOf(0.11f, 0.08f, 0.09f),
            shirtColorRgb = floatArrayOf(0.90f, 0.26f, 0.54f),
            secondaryColorRgb = floatArrayOf(0.99f, 0.94f, 0.86f),
            pantsColorRgb = floatArrayOf(0.19f, 0.22f, 0.35f),
            shoeColorRgb = floatArrayOf(0.96f, 0.72f, 0.82f),
            hairStyle = HairStyle.TWIN_BRAIDS,
            accessory = CharacterAccessory.PASTEL_BACKPACK_CLIPS
        )
    )

    fun byId(id: String?): CharacterProfile =
        ALL.firstOrNull { it.id == id } ?: ALL.first()
}

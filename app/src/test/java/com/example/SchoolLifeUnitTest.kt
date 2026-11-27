package com.example

import com.example.engine.Aabb
import com.example.engine.GlMath
import com.example.engine.WalkableSurface
import com.example.model.SchoolCharacters
import com.example.multiplayer.MultiplayerProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SchoolLifeUnitTest {
    @Test
    fun sevenPrimaryCharactersPresentAndDistinct() {
        val expected = listOf("Tilak", "Shreedhar", "Anuj", "Chandan", "Yuvraj", "Ayan", "Tejesvini")
        assertEquals(7, SchoolCharacters.ALL.size)
        assertEquals(expected, SchoolCharacters.ALL.map { it.displayName })
        assertEquals(7, SchoolCharacters.ALL.map { it.id }.toSet().size)
    }

    @Test
    fun chatSanitizationStripsHtmlAndEnforcesLength() {
        val dirty = "  <script>alert(1)</script> Hello   Friends!  "
        val clean = MultiplayerProtocol.sanitizeChat(dirty)
        assertEquals("alert(1) Hello Friends!", clean)
        assertTrue(MultiplayerProtocol.sanitizeChat("a".repeat(300)).length <= 160)
    }

    @Test
    fun roomCodeValidationNormalizesAlphanumeric() {
        assertEquals("VIDYA42", MultiplayerProtocol.validateRoomCode(" vidya-42! "))
    }

    @Test
    fun stairSurfaceHeightInterpolatesSmoothly() {
        val stair = WalkableSurface(
            minX = 20f,
            maxX = 25f,
            minZ = 0f,
            maxZ = 8f,
            yStart = 0f,
            yEnd = 4.5f,
            slopeAxis = WalkableSurface.SlopeAxis.Z_NORTH_UP
        )
        assertEquals(0f, stair.heightAt(22f, 8f), 0.01f)
        assertEquals(2.25f, stair.heightAt(22f, 4f), 0.01f)
        assertEquals(4.5f, stair.heightAt(22f, 0f), 0.01f)
    }

    @Test
    fun collisionPushesPlayerOutOfWallAabb() {
        val wall = listOf(Aabb(-2f, 0f, -2f, 2f, 3f, 2f))
        val (rx, rz) = GlMath.resolveCircleAabbXZ(0f, 0f, 1.8f, 0.42f, 1.7f, wall)
        assertTrue(rz >= 2.4f || rx != 0f)
    }
}

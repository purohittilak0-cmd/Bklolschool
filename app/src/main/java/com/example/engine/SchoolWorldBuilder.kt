package com.example.engine

import com.example.model.CampusZone
import com.example.model.InteractableObject
import com.example.model.InteractableType

data class DoorVisual(
    val id: String,
    val hingeX: Float,
    val hingeY: Float,
    val hingeZ: Float,
    val closedYaw: Float,
    val openYaw: Float,
    val width: Float = 1.6f
)

data class FanVisual(
    val x: Float,
    val y: Float,
    val z: Float
)

data class SeatPoint(
    val id: String,
    val label: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float
)

data class SchoolWorldData(
    val staticMesh: GpuMesh,
    val doorUnitMesh: GpuMesh,
    val fanMesh: GpuMesh,
    val cloudMesh: GpuMesh,
    val flagMesh: GpuMesh,
    val ballOrangeMesh: GpuMesh,
    val ballWhiteMesh: GpuMesh,
    val shadowDiscMesh: GpuMesh,
    val colliders: List<Aabb>,
    val walkableSurfaces: List<WalkableSurface>,
    val interactables: List<InteractableObject>,
    val doors: List<DoorVisual>,
    val fans: List<FanVisual>,
    val seats: List<SeatPoint>,
    val zones: List<CampusZone>
)

object SchoolWorldBuilder {

    fun build(lowPoly: Boolean): SchoolWorldData {
        val mb = MeshBuilder(120_000)
        val colliders = mutableListOf<Aabb>()
        val surfaces = mutableListOf<WalkableSurface>()
        val interactables = mutableListOf<InteractableObject>()
        val doors = mutableListOf<DoorVisual>()
        val fans = mutableListOf<FanVisual>()
        val seats = mutableListOf<SeatPoint>()

        fun addSolidBox(cx: Float, cy: Float, cz: Float, w: Float, h: Float, d: Float, r: Float, g: Float, b: Float, collide: Boolean = true) {
            mb.addBox(cx, cy, cz, w, h, d, r, g, b)
            if (collide) {
                colliders.add(Aabb(cx - w * 0.5f, cy - h * 0.5f, cz - d * 0.5f, cx + w * 0.5f, cy + h * 0.5f, cz + d * 0.5f))
            }
        }

        fun addBench(id: String, label: String, x: Float, y: Float, z: Float, yaw: Float) {
            mb.addRotatedBox(x, y + 0.42f, z, 2.2f, 0.14f, 0.7f, yaw, 0.58f, 0.34f, 0.18f)
            mb.addRotatedBox(x, y + 0.21f, z, 1.9f, 0.42f, 0.55f, yaw, 0.25f, 0.27f, 0.30f)
            val rad = Math.toRadians(yaw.toDouble())
            val backOffX = (-Math.sin(rad) * 0.28).toFloat()
            val backOffZ = (-Math.cos(rad) * 0.28).toFloat()
            mb.addRotatedBox(x + backOffX, y + 0.78f, z + backOffZ, 2.2f, 0.45f, 0.12f, yaw, 0.52f, 0.30f, 0.16f)
            seats.add(SeatPoint(id, label, x, y + 0.46f, z, yaw))
            interactables.add(InteractableObject(id, label, "Sit", InteractableType.SEAT, x, y + 0.5f, z, yaw, 2.5f, id))
        }

        fun addChairAndDesk(seatId: String, label: String, x: Float, y: Float, z: Float, yaw: Float, deskColorR: Float, deskColorG: Float, deskColorB: Float) {
            // Desk
            mb.addRotatedBox(x, y + 0.74f, z - 0.55f, 1.35f, 0.10f, 0.65f, yaw, deskColorR, deskColorG, deskColorB)
            mb.addRotatedBox(x, y + 0.36f, z - 0.55f, 1.15f, 0.70f, 0.48f, yaw, 0.35f, 0.38f, 0.42f)
            // Books & bag on desk
            mb.addBox(x - 0.25f, y + 0.84f, z - 0.55f, 0.34f, 0.08f, 0.24f, 0.88f, 0.24f, 0.24f)
            mb.addBox(x + 0.28f, y + 0.85f, z - 0.55f, 0.26f, 0.10f, 0.26f, 0.20f, 0.46f, 0.88f)
            // Chair
            mb.addRotatedBox(x, y + 0.44f, z + 0.22f, 0.58f, 0.08f, 0.52f, yaw, 0.62f, 0.38f, 0.20f)
            mb.addRotatedBox(x, y + 0.75f, z + 0.44f, 0.58f, 0.46f, 0.08f, yaw, 0.55f, 0.33f, 0.17f)
            mb.addRotatedBox(x, y + 0.22f, z + 0.22f, 0.46f, 0.44f, 0.44f, yaw, 0.28f, 0.30f, 0.34f)
            seats.add(SeatPoint(seatId, label, x, y + 0.46f, z + 0.22f, yaw))
            interactables.add(InteractableObject(seatId, label, "Sit", InteractableType.SEAT, x, y + 0.5f, z + 0.22f, yaw, 2.2f, seatId))
        }

        // 1. CAMPUS GROUND & ROAD
        mb.addBox(0f, -0.25f, 0f, 180f, 0.5f, 180f, 0.36f, 0.68f, 0.34f) // Lush campus lawn
        surfaces.add(WalkableSurface(-82f, 82f, -72f, 72f, 0f, 0f))

        // Asphalt road outside Main Gate & Bus Area
        mb.addBox(0f, 0.01f, 56f, 150f, 0.06f, 12f, 0.24f, 0.26f, 0.30f)
        for (rx in -60..60 step 10) {
            mb.addBox(rx.toFloat(), 0.045f, 56f, 4.5f, 0.02f, 0.35f, 0.96f, 0.92f, 0.80f)
        }

        // 2. MAIN GATE (South, Z = 44) & PERIMETER WALL
        addSolidBox(-40f, 1.5f, 44f, 68f, 3.0f, 0.8f, 0.94f, 0.86f, 0.72f)
        addSolidBox(40f, 1.5f, 44f, 68f, 3.0f, 0.8f, 0.94f, 0.86f, 0.72f)
        addSolidBox(-6.0f, 2.8f, 44f, 1.5f, 5.6f, 1.5f, 0.88f, 0.44f, 0.28f)
        addSolidBox(6.0f, 2.8f, 44f, 1.5f, 5.6f, 1.5f, 0.88f, 0.44f, 0.28f)
        mb.addBox(0f, 6.0f, 44f, 14.2f, 1.3f, 1.3f, 0.16f, 0.28f, 0.58f) // Gate Arch
        mb.addBox(0f, 6.0f, 44.7f, 10.5f, 0.75f, 0.12f, 0.98f, 0.76f, 0.18f) // School Signboard
        // Security Cabin
        addSolidBox(-10.5f, 1.4f, 41.2f, 3.6f, 2.8f, 3.2f, 0.95f, 0.92f, 0.86f)
        mb.addBox(-10.5f, 2.95f, 41.2f, 4.2f, 0.35f, 3.8f, 0.78f, 0.30f, 0.20f)
        mb.addBox(-10.5f, 1.4f, 42.85f, 1.4f, 1.1f, 0.1f, 0.55f, 0.82f, 0.96f)

        // 3. BUS AREA (Southwest outside/near gate)
        // Yellow Indian School Bus at (-24, 0, 50)
        addSolidBox(-24f, 1.65f, 50.5f, 9.5f, 2.6f, 2.8f, 0.98f, 0.76f, 0.10f)
        mb.addBox(-24f, 2.98f, 50.5f, 9.2f, 0.22f, 2.6f, 0.95f, 0.95f, 0.95f)
        mb.addBox(-24f, 1.95f, 51.95f, 7.2f, 0.85f, 0.08f, 0.22f, 0.32f, 0.45f)
        mb.addBox(-24f, 1.95f, 49.05f, 7.2f, 0.85f, 0.08f, 0.22f, 0.32f, 0.45f)
        mb.addBox(-19.2f, 1.95f, 50.5f, 0.1f, 1.1f, 2.4f, 0.45f, 0.75f, 0.92f) // Windshield
        for (wx in listOf(-27.2f, -20.8f)) {
            mb.addCylinder(wx, 0.48f, 51.9f, 0.48f, 0.48f, 0.3f, 10, 0.14f, 0.14f, 0.16f)
            mb.addCylinder(wx, 0.48f, 49.1f, 0.48f, 0.48f, 0.3f, 10, 0.14f, 0.14f, 0.16f)
        }
        // Bus Stop Shelter
        addSolidBox(-12f, 1.4f, 48.2f, 4.4f, 2.8f, 0.25f, 0.25f, 0.45f, 0.75f)
        mb.addBox(-12f, 2.85f, 49.2f, 4.8f, 0.22f, 2.4f, 0.92f, 0.44f, 0.24f)
        interactables.add(InteractableObject("school_bus", "School Bus", "Inspect Bus", InteractableType.SCHOOL_BUS, -19f, 1f, 50.5f, 0f, 3.4f))

        // 4. MAIN COURTYARD (X = -20..20, Z = 10..43)
        mb.addBox(0f, 0.02f, 26.5f, 40f, 0.06f, 34f, 0.88f, 0.82f, 0.70f) // Courtyard Sandstone
        mb.addBox(0f, 0.04f, 35.5f, 7.5f, 0.04f, 16f, 0.78f, 0.68f, 0.56f) // Central Walkway
        // Flagpole & Plaza Monument at (0, 0, 27)
        mb.addCylinder(0f, 0.25f, 27f, 2.4f, 2.7f, 0.5f, 14, 0.94f, 0.92f, 0.88f)
        mb.addCylinder(0f, 4.2f, 27f, 0.09f, 0.12f, 8.0f, 8, 0.85f, 0.86f, 0.90f)
        colliders.add(Aabb(-2.4f, 0f, 24.6f, 2.4f, 1.5f, 29.4f))
        // Courtyard Flowerbeds & Benches
        for ((fx, fz) in listOf(-10f to 31f, 10f to 31f, -10f to 21f, 10f to 21f)) {
            addSolidBox(fx, 0.28f, fz, 3.6f, 0.56f, 2.2f, 0.62f, 0.34f, 0.22f)
            mb.addBox(fx, 0.58f, fz, 3.1f, 0.14f, 1.7f, 0.22f, 0.64f, 0.28f)
        }
        addBench("bench_courtyard_1", "Courtyard Bench", -6.5f, 0f, 27f, 90f)
        addBench("bench_courtyard_2", "Courtyard Bench", 6.5f, 0f, 27f, -90f)
        addBench("bench_courtyard_3", "Courtyard Bench", -6.5f, 0f, 15f, 0f)
        addBench("bench_courtyard_4", "Courtyard Bench", 6.5f, 0f, 15f, 0f)

        // 5. THREE-FLOOR SCHOOL BUILDING + ACCESSIBLE TERRACE (X = -28..28, Z = -22..8)
        // Floors: Ground (0), 1F (4.5), 2F (9.0), Terrace (13.5)
        val floorHeights = listOf(0f, 4.5f, 9.0f, 13.5f)
        // Floor slabs (leave central stairwells open at X = -25..-19, Z = 0..8 and X = 19..25, Z = 0..8)
        for ((idx, fy) in floorHeights.withIndex()) {
            if (idx > 0) {
                // Main floor deck (Z = -22..0)
                mb.addBox(0f, fy - 0.15f, -11f, 56f, 0.30f, 22f, 0.90f, 0.86f, 0.78f)
                surfaces.add(WalkableSurface(-27.5f, 27.5f, -21.5f, 0.2f, fy, fy))
                // Corridor balcony deck (Z = 0..8, center X = -18.5..18.5)
                mb.addBox(0f, fy - 0.15f, 4f, 37f, 0.30f, 8f, 0.86f, 0.82f, 0.74f)
                surfaces.add(WalkableSurface(-18.5f, 18.5f, 0f, 7.8f, fy, fy))
                // South Balcony / Terrace Railing
                addSolidBox(0f, fy + 0.55f, 7.8f, 37f, 1.1f, 0.22f, 0.20f, 0.32f, 0.54f)
            } else {
                mb.addBox(0f, 0.02f, -7f, 56f, 0.06f, 30f, 0.92f, 0.90f, 0.84f)
            }
        }
        // Terrace full perimeter railings
        addSolidBox(-27.7f, 14.1f, -7f, 0.4f, 1.2f, 30f, 0.88f, 0.44f, 0.28f)
        addSolidBox(27.7f, 14.1f, -7f, 0.4f, 1.2f, 30f, 0.88f, 0.44f, 0.28f)
        addSolidBox(0f, 14.1f, -21.7f, 56f, 1.2f, 0.4f, 0.88f, 0.44f, 0.28f)
        addSolidBox(-23f, 14.1f, 7.8f, 9f, 1.2f, 0.4f, 0.88f, 0.44f, 0.28f)
        addSolidBox(23f, 14.1f, 7.8f, 9f, 1.2f, 0.4f, 0.88f, 0.44f, 0.28f)
        // Terrace benches & water tanks
        addBench("bench_terrace_1", "Terrace Bench", -8f, 13.5f, -8f, 0f)
        addBench("bench_terrace_2", "Terrace Bench", 8f, 13.5f, -8f, 0f)
        mb.addCylinder(-22f, 14.7f, -17f, 1.3f, 1.3f, 2.4f, 10, 0.16f, 0.18f, 0.24f)
        mb.addCylinder(-19f, 14.7f, -17f, 1.3f, 1.3f, 2.4f, 10, 0.16f, 0.18f, 0.24f)

        // Exterior & Interior Walls for Floors 0, 1, 2 (height 4.5m each)
        for (level in 0..2) {
            val fy = level * 4.5f
            val wallCy = fy + 2.25f
            // Back north wall
            addSolidBox(0f, wallCy, -21.8f, 56f, 4.5f, 0.5f, 0.96f, 0.90f, 0.78f)
            // West & East outer walls
            addSolidBox(-27.8f, wallCy, -7f, 0.5f, 4.5f, 30f, 0.95f, 0.88f, 0.76f)
            addSolidBox(27.8f, wallCy, -7f, 0.5f, 4.5f, 30f, 0.95f, 0.88f, 0.76f)
            // Classroom front corridor wall (Z = -2) with doorway gaps!
            addSolidBox(-20f, wallCy, -2f, 15f, 4.5f, 0.4f, 0.94f, 0.88f, 0.76f) // West wing wall
            addSolidBox(-7.5f, wallCy, -2f, 5.5f, 4.5f, 0.4f, 0.94f, 0.88f, 0.76f)
            addSolidBox(0f, wallCy, -2f, 4.5f, 4.5f, 0.4f, 0.94f, 0.88f, 0.76f)
            addSolidBox(7.5f, wallCy, -2f, 5.5f, 4.5f, 0.4f, 0.94f, 0.88f, 0.76f)
            addSolidBox(20f, wallCy, -2f, 15f, 4.5f, 0.4f, 0.94f, 0.88f, 0.76f)
            // Room divider walls inside
            addSolidBox(-12.5f, wallCy, -12f, 0.4f, 4.5f, 19.5f, 0.92f, 0.89f, 0.82f)
            addSolidBox(0f, wallCy, -12f, 0.4f, 4.5f, 19.5f, 0.92f, 0.89f, 0.82f)
            addSolidBox(12.5f, wallCy, -12f, 0.4f, 4.5f, 19.5f, 0.92f, 0.89f, 0.82f)

            // Front facade pillars along Z = 7.8
            for (px in listOf(-27.5f, -18.5f, -10f, -3.5f, 3.5f, 10f, 18.5f, 27.5f)) {
                addSolidBox(px, wallCy, 7.8f, 0.8f, 4.5f, 0.8f, 0.86f, 0.40f, 0.24f)
            }
            // Decorative Windows on back wall
            for (wx in -22..22 step 6) {
                mb.addBox(wx.toFloat(), fy + 2.4f, -21.45f, 2.4f, 1.6f, 0.15f, 0.56f, 0.80f, 0.96f)
            }
        }

        // School Building Banner & Bell
        mb.addBox(0f, 13.9f, 8.1f, 18f, 1.3f, 0.35f, 0.14f, 0.26f, 0.56f)
        mb.addBox(0f, 13.9f, 8.3f, 14f, 0.75f, 0.12f, 0.98f, 0.76f, 0.18f)
        mb.addCylinder(4.6f, 2.1f, 8.3f, 0.25f, 0.42f, 0.55f, 10, 0.96f, 0.78f, 0.18f)
        interactables.add(InteractableObject("school_bell", "Brass School Bell", "Ring Bell", InteractableType.SCHOOL_BELL, 4.6f, 1.5f, 8.6f, 0f, 2.8f))
        mb.addBox(-4.6f, 2.1f, 8.25f, 2.4f, 1.4f, 0.15f, 0.18f, 0.48f, 0.34f) // Notice board
        interactables.add(InteractableObject("notice_board_main", "School Notice Board", "Read Notices", InteractableType.NOTICE_BOARD, -4.6f, 1.5f, 8.6f, 0f, 2.8f))

        // Openable Corridor Doors
        val doorCoords = listOf(
            "door_principal" to (-11.6f to 0f),
            "door_10a" to (-3.6f to 0f),
            "door_10b" to (3.6f to 0f),
            "door_washroom" to (11.6f to 0f),
            "door_library" to (-3.6f to 4.5f),
            "door_lab" to (3.6f to 4.5f)
        )
        for ((doorId, pos) in doorCoords) {
            doors.add(DoorVisual(doorId, pos.first - 0.8f, pos.second, -2.0f, 0f, 85f))
            interactables.add(InteractableObject(doorId, "Classroom Door", "Open / Close", InteractableType.DOOR, pos.first, pos.second + 1f, -2.0f, 0f, 2.8f, doorId))
        }

        // Staircases connecting Ground -> 1F -> 2F -> Terrace (West at X = -22, East at X = 22)
        for (level in 0..2) {
            val y0 = level * 4.5f
            val y1 = (level + 1) * 4.5f
            for (sx in listOf(-22.5f, 22.5f)) {
                val steps = if (lowPoly) 9 else 14
                for (s in 0 until steps) {
                    val t = (s + 0.5f) / steps
                    val sy = y0 + (y1 - y0) * t
                    val sz = 7.4f - t * 7.2f
                    mb.addBox(sx, sy - 0.15f, sz, 4.6f, 0.30f, 7.6f / steps, 0.78f, 0.72f, 0.64f)
                }
                surfaces.add(
                    WalkableSurface(
                        minX = sx - 2.4f,
                        maxX = sx + 2.4f,
                        minZ = 0f,
                        maxZ = 7.8f,
                        yStart = y0,
                        yEnd = y1,
                        slopeAxis = WalkableSurface.SlopeAxis.Z_NORTH_UP
                    )
                )
            }
        }

        // 6. CLASSROOM 10-A (Ground, X = -12..0, Z = -21..-3) & 10-B (X = 0..12, Z = -21..-3)
        for ((roomOffset, prefix) in listOf(-6.2f to "10a", 6.2f to "10b")) {
            // Blackboard & Teacher Desk
            mb.addBox(roomOffset, 2.1f, -21.3f, 5.2f, 1.8f, 0.15f, 0.12f, 0.36f, 0.22f)
            interactables.add(InteractableObject("bb_$prefix", "Classroom Blackboard", "Read / Write", InteractableType.BLACKBOARD, roomOffset, 1.4f, -20.5f, 0f, 2.8f, prefix))
            mb.addBox(roomOffset, 0.45f, -18.5f, 2.4f, 0.9f, 1.0f, 0.54f, 0.32f, 0.18f)
            // Ceiling fan
            fans.add(FanVisual(roomOffset, 4.15f, -12f))
            // Student desks & sittable chairs (2 rows x 2 cols)
            for (row in 0..1) {
                for (col in 0..1) {
                    val dx = roomOffset + (col - 0.5f) * 3.4f
                    val dz = -14.5f + row * 4.2f
                    addChairAndDesk("seat_${prefix}_${row}_$col", "Class $prefix Desk", dx, 0f, dz, 0f, 0.85f, 0.64f, 0.38f)
                }
            }
        }
        // Quiz Podium inside Classroom 10-B
        mb.addCylinder(9.5f, 0.6f, -18.5f, 0.55f, 0.65f, 1.2f, 8, 0.16f, 0.35f, 0.78f)
        interactables.add(InteractableObject("mg_quiz", "School Quiz Podium", "Start School Quiz", InteractableType.MINIGAME_QUIZ, 9.5f, 1f, -18.5f, 0f, 3.0f))

        // 7. PRINCIPAL'S OFFICE (Ground West, X = -27..-13, Z = -21..-3)
        mb.addBox(-20f, 0.48f, -16f, 3.2f, 0.96f, 1.4f, 0.42f, 0.24f, 0.14f) // Executive Desk
        mb.addBox(-20.4f, 1.25f, -16f, 0.9f, 0.6f, 0.12f, 0.16f, 0.18f, 0.22f) // Computer Monitor
        mb.addBox(-25.8f, 1.4f, -18f, 1.2f, 2.8f, 2.4f, 0.55f, 0.58f, 0.62f) // File Cabinet
        addBench("seat_principal_1", "Principal's Office Chair", -20f, 0f, -14.2f, 180f)

        // 8. WASHROOM AREAS (Ground East, X = 13..27, Z = -21..-3)
        mb.addBox(16.5f, 2.6f, -2.5f, 2.2f, 0.6f, 0.15f, 0.22f, 0.54f, 0.88f) // Boys sign
        mb.addBox(23.5f, 2.6f, -2.5f, 2.2f, 0.6f, 0.15f, 0.88f, 0.36f, 0.62f) // Girls sign
        mb.addBox(20f, 1.1f, -12f, 0.4f, 2.2f, 16f, 0.88f, 0.94f, 0.96f) // Clean tiled partition

        // 9. LIBRARY (1st Floor West-Center, Y = 4.5, X = -12..0, Z = -21..-3)
        for (bx in listOf(-10.5f, -7.0f, -3.5f)) {
            addSolidBox(bx, 5.75f, -17f, 1.0f, 2.5f, 4.2f, 0.48f, 0.28f, 0.16f)
            mb.addBox(bx + 0.52f, 6.2f, -17f, 0.12f, 0.5f, 3.6f, 0.88f, 0.30f, 0.28f)
            mb.addBox(bx + 0.52f, 5.4f, -17f, 0.12f, 0.5f, 3.6f, 0.22f, 0.55f, 0.85f)
        }
        addChairAndDesk("seat_library_1", "Library Reading Seat", -8f, 4.5f, -9f, 0f, 0.72f, 0.50f, 0.28f)
        addChairAndDesk("seat_library_2", "Library Reading Seat", -4.5f, 4.5f, -9f, 0f, 0.72f, 0.50f, 0.28f)
        interactables.add(InteractableObject("library_book_1", "History & Science Encyclopedia", "Read Book", InteractableType.BOOK, -8f, 5.3f, -9.5f, 0f, 2.6f))
        fans.add(FanVisual(-6.2f, 8.65f, -12f))

        // 10. CANTEEN PAVILION (West Courtyard, X = -44..-24, Z = 14..34)
        mb.addBox(-34f, 0.04f, 24f, 18f, 0.08f, 18f, 0.94f, 0.86f, 0.74f)
        mb.addBox(-34f, 4.2f, 24f, 19f, 0.35f, 19f, 0.86f, 0.36f, 0.22f) // Canteen Roof
        for ((px, pz) in listOf(-42f to 16f, -26f to 16f, -42f to 32f, -26f to 32f)) {
            addSolidBox(px, 2.1f, pz, 0.6f, 4.2f, 0.6f, 0.92f, 0.88f, 0.80f)
        }
        // Food Counter & Menu Board
        addSolidBox(-40f, 0.6f, 24f, 2.2f, 1.2f, 10f, 0.88f, 0.52f, 0.22f)
        mb.addBox(-42.5f, 2.6f, 24f, 0.2f, 1.5f, 5.6f, 0.16f, 0.24f, 0.30f) // Menu Board
        interactables.add(InteractableObject("canteen_counter", "Canteen Food Counter", "Order Snack", InteractableType.CANTEEN_COUNTER, -38.5f, 1f, 24f, 90f, 3.0f))
        addChairAndDesk("seat_canteen_1", "Canteen Table Seat", -33f, 0f, 20f, 90f, 0.95f, 0.72f, 0.32f)
        addChairAndDesk("seat_canteen_2", "Canteen Table Seat", -33f, 0f, 28f, 90f, 0.95f, 0.72f, 0.32f)
        addBench("bench_canteen_3", "Canteen Bench", -28.5f, 0f, 24f, -90f)

        // 11. PLAYGROUND: BASKETBALL COURT, CRICKET GROUND, FOOTBALL FIELD (East, X = 28..68)
        // Basketball Court (X = 31..49, Z = 16..34)
        mb.addBox(40f, 0.03f, 25f, 18f, 0.06f, 18f, 0.78f, 0.42f, 0.28f)
        mb.addBox(40f, 0.065f, 25f, 17.4f, 0.01f, 0.18f, 0.98f, 0.98f, 0.98f) // Midcourt line
        for (hx in listOf(31.5f, 48.5f)) {
            val dir = if (hx < 40f) 1f else -1f
            addSolidBox(hx, 1.9f, 25f, 0.25f, 3.8f, 0.25f, 0.22f, 0.24f, 0.28f)
            mb.addBox(hx + dir * 0.45f, 3.35f, 25f, 0.12f, 1.2f, 1.8f, 0.96f, 0.96f, 0.98f)
            mb.addCylinder(hx + dir * 0.85f, 2.95f, 25f, 0.34f, 0.34f, 0.08f, 10, 0.94f, 0.36f, 0.14f)
        }
        interactables.add(InteractableObject("mg_basketball", "Basketball Court", "Play Basketball", InteractableType.MINIGAME_BASKETBALL, 40f, 0.5f, 25f, 0f, 3.4f))

        // Cricket Pitch & Stumps (X = 52..68, Z = -10..14)
        mb.addBox(60f, 0.025f, 2f, 3.2f, 0.05f, 18f, 0.84f, 0.74f, 0.54f) // Cricket Pitch
        for (sz in listOf(-5.5f, 9.5f)) {
            for (sx in listOf(-0.22f, 0f, 0.22f)) {
                mb.addCylinder(60f + sx, 0.45f, sz, 0.04f, 0.04f, 0.9f, 6, 0.92f, 0.78f, 0.42f)
            }
        }
        interactables.add(InteractableObject("mg_cricket", "Cricket Pitch", "Play Cricket", InteractableType.MINIGAME_CRICKET, 60f, 0.5f, 8.5f, 0f, 3.5f))

        // Football Field (X = 32..48, Z = -22..8)
        mb.addBox(40f, 0.02f, -7f, 16f, 0.04f, 28f, 0.24f, 0.58f, 0.26f)
        mb.addBox(40f, 0.045f, -7f, 15.6f, 0.01f, 0.18f, 0.98f, 0.98f, 0.98f)
        for (gz in listOf(-20.5f, 6.5f)) {
            addSolidBox(37.5f, 1.2f, gz, 0.18f, 2.4f, 0.18f, 0.96f, 0.96f, 0.96f)
            addSolidBox(42.5f, 1.2f, gz, 0.18f, 2.4f, 0.18f, 0.96f, 0.96f, 0.96f)
            mb.addBox(40f, 2.4f, gz, 5.2f, 0.18f, 0.18f, 0.96f, 0.96f, 0.96f)
        }
        addBench("bench_playground_1", "Spectator Bench", 29.8f, 0f, 18f, 90f)
        addBench("bench_playground_2", "Spectator Bench", 29.8f, 0f, -6f, 90f)

        // Campus Race & Hide-and-Seek Triggers
        mb.addCylinder(24f, 1.8f, 34f, 0.18f, 0.22f, 3.6f, 8, 0.98f, 0.34f, 0.22f)
        mb.addBox(24f, 3.6f, 34f, 2.6f, 0.7f, 0.25f, 0.98f, 0.76f, 0.16f)
        interactables.add(InteractableObject("mg_race", "Campus Race Start", "Start Race", InteractableType.MINIGAME_RACE, 24f, 0.5f, 34f, 0f, 3.2f))
        interactables.add(InteractableObject("mg_hide_seek", "Hide & Seek Tree", "Play Hide & Seek", InteractableType.MINIGAME_HIDE_SEEK, -16f, 0.5f, 35f, 0f, 3.2f))

        // 12. TREES AROUND CAMPUS (Neem & Gulmohar blossom trees)
        val treeSpots = listOf(
            Triple(-16f, 35f, 1.15f), Triple(16f, 35f, 1.1f),
            Triple(-22f, 40f, 1.2f), Triple(22f, 40f, 1.2f),
            Triple(-38f, 40f, 1.3f), Triple(52f, 38f, 1.25f),
            Triple(68f, 22f, 1.2f), Triple(-44f, 8f, 1.1f),
            Triple(-36f, -12f, 1.2f), Triple(54f, -24f, 1.15f)
        )
        treeSpots.forEachIndexed { idx, (tx, tz, sc) ->
            val isGulmohar = idx % 3 == 1
            if (isGulmohar) {
                mb.addTree(tx, 0f, tz, sc, 0.94f, 0.38f, 0.20f)
            } else {
                mb.addTree(tx, 0f, tz, sc, 0.20f, 0.58f, 0.24f)
            }
            colliders.add(Aabb(tx - 0.55f, 0f, tz - 0.55f, tx + 0.55f, 4f, tz + 0.55f))
        }

        // Dynamic Unit Meshes
        val doorBuilder = MeshBuilder(512).apply {
            addBox(0.8f, 1.15f, 0f, 1.6f, 2.3f, 0.12f, 0.56f, 0.34f, 0.18f)
            addBox(1.38f, 1.1f, 0.08f, 0.12f, 0.18f, 0.08f, 0.96f, 0.80f, 0.25f)
        }
        val fanBuilder = MeshBuilder(512).apply {
            addCylinder(0f, 0.25f, 0f, 0.06f, 0.06f, 0.5f, 6, 0.90f, 0.90f, 0.92f)
            addBox(0f, 0f, 0f, 2.2f, 0.06f, 0.22f, 0.96f, 0.94f, 0.88f)
            addBox(0f, 0f, 0f, 0.22f, 0.06f, 2.2f, 0.96f, 0.94f, 0.88f)
        }
        val cloudBuilder = MeshBuilder(1024).apply {
            addEllipsoid(0f, 0f, 0f, 4.2f, 1.4f, 2.4f, 5, 7, 0.98f, 0.99f, 1.0f)
            addEllipsoid(2.6f, -0.2f, 0.4f, 2.6f, 1.1f, 1.9f, 5, 7, 0.96f, 0.98f, 1.0f)
            addEllipsoid(-2.4f, -0.3f, -0.3f, 2.4f, 1.0f, 1.8f, 5, 7, 0.96f, 0.98f, 1.0f)
        }
        val flagBuilder = MeshBuilder(256).apply {
            addBox(0.85f, 0.35f, 0f, 1.7f, 0.32f, 0.06f, 0.98f, 0.54f, 0.14f)
            addBox(0.85f, 0.03f, 0f, 1.7f, 0.32f, 0.06f, 0.98f, 0.98f, 0.98f)
            addBox(0.85f, -0.29f, 0f, 1.7f, 0.32f, 0.06f, 0.14f, 0.58f, 0.26f)
        }
        val ballOrangeBuilder = MeshBuilder(512).apply {
            addSphere(0f, 0f, 0f, 0.28f, 6, 8, 0.94f, 0.42f, 0.12f)
        }
        val ballWhiteBuilder = MeshBuilder(512).apply {
            addSphere(0f, 0f, 0f, 0.26f, 6, 8, 0.96f, 0.96f, 0.96f)
        }
        val shadowBuilder = MeshBuilder(256).apply {
            addCylinder(0f, 0.02f, 0f, 0.45f, 0.45f, 0.02f, 10, 0.12f, 0.14f, 0.18f)
        }

        val zones = listOf(
            CampusZone("gate", "Main Gate", 0, -14f, 14f, 40f, 48f, 0xFFEA580C),
            CampusZone("bus", "Bus Area", 0, -34f, -8f, 46f, 62f, 0xFFF59E0B),
            CampusZone("courtyard", "Main Courtyard", 0, -20f, 20f, 10f, 40f, 0xFFD97706),
            CampusZone("canteen", "Canteen", 0, -44f, -24f, 14f, 34f, 0xFFF97316),
            CampusZone("principal", "Principal's Office", 0, -28f, -13f, -22f, -2f, 0xFF7C3AED),
            CampusZone("class10a", "Class 10-A", 0, -12f, 0f, -22f, -2f, 0xFF2563EB),
            CampusZone("class10b", "Class 10-B", 0, 0f, 12f, -22f, -2f, 0xFF2563EB),
            CampusZone("washroom", "Washrooms", 0, 13f, 28f, -22f, -2f, 0xFF0891B2),
            CampusZone("library", "Library (1F)", 1, -18f, 0f, -22f, -2f, 0xFF059669),
            CampusZone("lab", "Science Lab (1F)", 1, 0f, 18f, -22f, -2f, 0xFF10B981),
            CampusZone("senior", "Senior Hall (2F)", 2, -20f, 20f, -22f, 8f, 0xFF4F46E5),
            CampusZone("terrace", "School Terrace", 3, -28f, 28f, -22f, 8f, 0xFF0EA5E9),
            CampusZone("basketball", "Basketball Court", 0, 30f, 50f, 15f, 35f, 0xFFDC2626),
            CampusZone("cricket", "Cricket Ground", 0, 50f, 70f, -12f, 16f, 0xFF16A34A),
            CampusZone("football", "Football Field", 0, 30f, 49f, -24f, 10f, 0xFF15803D)
        )

        return SchoolWorldData(
            staticMesh = mb.build(),
            doorUnitMesh = doorBuilder.build(),
            fanMesh = fanBuilder.build(),
            cloudMesh = cloudBuilder.build(),
            flagMesh = flagBuilder.build(),
            ballOrangeMesh = ballOrangeBuilder.build(),
            ballWhiteMesh = ballWhiteBuilder.build(),
            shadowDiscMesh = shadowBuilder.build(),
            colliders = colliders,
            walkableSurfaces = surfaces,
            interactables = interactables,
            doors = doors,
            fans = fans,
            seats = seats,
            zones = zones
        )
    }
}

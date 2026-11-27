package com.example.engine

import android.opengl.Matrix
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class Aabb(
    val minX: Float,
    val minY: Float,
    val minZ: Float,
    val maxX: Float,
    val maxY: Float,
    val maxZ: Float
) {
    fun containsXZ(x: Float, z: Float, margin: Float = 0f): Boolean =
        x >= minX - margin && x <= maxX + margin && z >= minZ - margin && z <= maxZ + margin
}

data class WalkableSurface(
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
    val yStart: Float,
    val yEnd: Float,
    val slopeAxis: SlopeAxis = SlopeAxis.NONE
) {
    enum class SlopeAxis { NONE, Z_NORTH_UP, Z_SOUTH_UP, X_EAST_UP, X_WEST_UP }

    fun heightAt(x: Float, z: Float): Float {
        return when (slopeAxis) {
            SlopeAxis.NONE -> yStart
            SlopeAxis.Z_NORTH_UP -> {
                val t = ((maxZ - z) / (maxZ - minZ).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                yStart + (yEnd - yStart) * t
            }
            SlopeAxis.Z_SOUTH_UP -> {
                val t = ((z - minZ) / (maxZ - minZ).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                yStart + (yEnd - yStart) * t
            }
            SlopeAxis.X_EAST_UP -> {
                val t = ((x - minX) / (maxX - minX).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                yStart + (yEnd - yStart) * t
            }
            SlopeAxis.X_WEST_UP -> {
                val t = ((maxX - x) / (maxX - minX).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                yStart + (yEnd - yStart) * t
            }
        }
    }
}

object GlMath {
    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    fun lerpAngleDeg(from: Float, to: Float, t: Float): Float {
        var diff = ((to - from + 540f) % 360f) - 180f
        if (diff < -180f) diff += 360f
        return from + diff * t.coerceIn(0f, 1f)
    }

    fun resolveCircleAabbXZ(
        px: Float,
        py: Float,
        pz: Float,
        radius: Float,
        playerHeight: Float,
        boxes: List<Aabb>
    ): Pair<Float, Float> {
        var x = px
        var z = pz
        for (box in boxes) {
            // Only collide if vertically overlapping
            if (py + playerHeight <= box.minY + 0.05f || py >= box.maxY - 0.15f) continue
            val closestX = max(box.minX, min(x, box.maxX))
            val closestZ = max(box.minZ, min(z, box.maxZ))
            val dx = x - closestX
            val dz = z - closestZ
            val distSq = dx * dx + dz * dz
            if (distSq < radius * radius) {
                if (distSq > 1e-6f) {
                    val dist = sqrt(distSq)
                    val overlap = radius - dist
                    x += (dx / dist) * overlap
                    z += (dz / dist) * overlap
                } else {
                    // Inside box center fallback: push out along nearest edge
                    val penLeft = abs(x - box.minX)
                    val penRight = abs(box.maxX - x)
                    val penTop = abs(z - box.minZ)
                    val penBottom = abs(box.maxZ - z)
                    val minPen = min(min(penLeft, penRight), min(penTop, penBottom))
                    when (minPen) {
                        penLeft -> x = box.minX - radius
                        penRight -> x = box.maxX + radius
                        penTop -> z = box.minZ - radius
                        else -> z = box.maxZ + radius
                    }
                }
            }
        }
        return x to z
    }

    fun clipCameraDistance(
        targetX: Float,
        targetY: Float,
        targetZ: Float,
        camDirX: Float,
        camDirY: Float,
        camDirZ: Float,
        desiredDistance: Float,
        boxes: List<Aabb>
    ): Float {
        var safeDist = desiredDistance
        val steps = 10
        for (i in 1..steps) {
            val t = (i.toFloat() / steps) * desiredDistance
            val cx = targetX + camDirX * t
            val cy = targetY + camDirY * t
            val cz = targetZ + camDirZ * t
            if (cy < 0.35f) {
                safeDist = min(safeDist, (t - 0.3f).coerceAtLeast(1.8f))
                break
            }
            val hit = boxes.any { box ->
                cx in (box.minX - 0.15f)..(box.maxX + 0.15f) &&
                    cy in (box.minY - 0.15f)..(box.maxY + 0.15f) &&
                    cz in (box.minZ - 0.15f)..(box.maxZ + 0.15f)
            }
            if (hit) {
                safeDist = min(safeDist, (t - 0.45f).coerceAtLeast(1.8f))
                break
            }
        }
        return safeDist
    }

    fun projectToScreen(
        worldX: Float,
        worldY: Float,
        worldZ: Float,
        vpMatrix: FloatArray,
        viewportWidth: Int,
        viewportHeight: Int
    ): Pair<Float, Float>? {
        val vec = floatArrayOf(worldX, worldY, worldZ, 1f)
        val out = FloatArray(4)
        Matrix.multiplyMV(out, 0, vpMatrix, 0, vec, 0)
        if (out[3] <= 0.05f) return null
        val ndcX = out[0] / out[3]
        val ndcY = out[1] / out[3]
        if (ndcX < -1.2f || ndcX > 1.2f || ndcY < -1.2f || ndcY > 1.2f) return null
        val screenX = (ndcX * 0.5f + 0.5f) * viewportWidth
        val screenY = (1f - (ndcY * 0.5f + 0.5f)) * viewportHeight
        return screenX to screenY
    }
}

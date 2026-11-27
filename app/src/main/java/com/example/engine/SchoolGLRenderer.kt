package com.example.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.audio.SoundEngine
import com.example.model.AnimationState
import com.example.model.CampusZone
import com.example.model.EmoteType
import com.example.model.GameSettings
import com.example.model.GraphicsQuality
import com.example.model.InteractableObject
import com.example.model.PlayerNetworkState
import com.example.model.SchoolPeriod
import com.example.model.ScreenState
import java.util.concurrent.ConcurrentHashMap
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

data class OverheadTag(
    val playerId: String,
    val label: String,
    val emoteBadge: String?,
    val screenX: Float,
    val screenY: Float,
    val isLocal: Boolean
)

data class PlayerSnapshot(
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val animState: AnimationState,
    val floorLevel: Int,
    val currentZoneName: String,
    val nearestInteractable: InteractableObject?,
    val overheadTags: List<OverheadTag>
)

private class RemoteRenderState(
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float,
    var targetX: Float,
    var targetY: Float,
    var targetZ: Float,
    var targetYaw: Float,
    var animState: AnimationState,
    var characterId: String?,
    var displayName: String,
    var activeEmote: EmoteType?,
    var emoteExpiresAt: Long
)

class SchoolGLRenderer(
    private val soundEngine: SoundEngine,
    private val onWorldBuilt: (SchoolWorldData) -> Unit,
    private val onSnapshotUpdate: (PlayerSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    private var shader: ShaderProgram? = null
    private var worldData: SchoolWorldData? = null
    private val characterRenderer = Character3DRenderer()

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var viewportW = 1280
    private var viewportH = 720
    private var lastFrameNs = System.nanoTime()
    private var totalTimeSec = 0f
    private var lastSnapshotEmitMs = 0L

    // Volatile shared state updated from UI/ViewModel thread
    @Volatile var screenState: ScreenState = ScreenState.START_MENU
    @Volatile var previewCharacterId: String = "tilak"
    @Volatile var previewAnimState: AnimationState = AnimationState.IDLE
    @Volatile var previewSpinOffsetDeg: Float = 0f
    @Volatile var localPlayerId: String = "local"
    @Volatile var localCharacterId: String = "tilak"
    @Volatile var localDisplayName: String = "Tilak"
    @Volatile var settings: GameSettings = GameSettings()
    @Volatile var schoolPeriod: SchoolPeriod = SchoolPeriod.MORNING
    @Volatile var openDoors: Set<String> = emptySet()

    // Input state
    @Volatile var moveInputX: Float = 0f
    @Volatile var moveInputY: Float = 0f
    @Volatile var isRunning: Boolean = false
    @Volatile var isSitting: Boolean = false

    // Local player physics state
    @Volatile var playerX: Float = 0f
    @Volatile var playerY: Float = 0f
    @Volatile var playerZ: Float = 40f
    @Volatile var playerYaw: Float = 180f
    private var velY: Float = 0f
    private var onGround: Boolean = true
    private var localEmoteAnim: AnimationState? = null
    private var localEmoteBadge: String? = null
    private var localEmoteExpiresAt: Long = 0L

    // Camera state
    @Volatile var camYaw: Float = 180f
    @Volatile var camPitch: Float = 18f
    private var smoothCamX = 0f
    private var smoothCamY = 5f
    private var smoothCamZ = 48f

    private val remotePlayers = ConcurrentHashMap<String, RemoteRenderState>()

    // Dynamic basketball/race visuals
    @Volatile var basketballInAirPos: FloatArray? = null

    fun orbitCamera(dx: Float, dy: Float) {
        if (screenState == ScreenState.LOBBY) {
            previewSpinOffsetDeg += dx * 0.45f
            return
        }
        val sens = 0.24f * settings.cameraSensitivity
        camYaw = (camYaw - dx * sens) % 360f
        val ySign = if (settings.invertCameraY) -1f else 1f
        camPitch = (camPitch + dy * sens * ySign).coerceIn(-10f, 58f)
    }

    fun triggerJump() {
        if (isSitting || !onGround) return
        velY = 7.9f
        onGround = false
        soundEngine.playJump()
    }

    fun triggerLocalEmote(emote: EmoteType) {
        localEmoteAnim = emote.animState
        localEmoteBadge = emote.badgeText
        localEmoteExpiresAt = System.currentTimeMillis() + 2800L
        soundEngine.playEmoteChime()
    }

    fun teleportTo(x: Float, y: Float, z: Float, yaw: Float) {
        playerX = x
        playerY = y
        playerZ = z
        playerYaw = yaw
        velY = 0f
        onGround = true
        isSitting = false
        camYaw = yaw
    }

    fun sitAt(x: Float, y: Float, z: Float, yaw: Float) {
        playerX = x
        playerY = y - 0.1f
        playerZ = z
        playerYaw = yaw
        velY = 0f
        onGround = true
        isSitting = true
    }

    fun standUp() {
        isSitting = false
        playerY = max(0f, playerY)
    }

    fun syncRemotePlayers(players: List<PlayerNetworkState>, localId: String) {
        val activeIds = mutableSetOf<String>()
        for (p in players) {
            if (p.playerId == localId) continue
            activeIds.add(p.playerId)
            val existing = remotePlayers[p.playerId]
            if (existing == null) {
                remotePlayers[p.playerId] = RemoteRenderState(
                    x = p.x, y = p.y, z = p.z, yaw = p.yaw,
                    targetX = p.x, targetY = p.y, targetZ = p.z, targetYaw = p.yaw,
                    animState = p.animState,
                    characterId = p.characterId,
                    displayName = p.displayName,
                    activeEmote = p.activeEmote,
                    emoteExpiresAt = p.emoteExpiresAt
                )
            } else {
                existing.targetX = p.x
                existing.targetY = p.y
                existing.targetZ = p.z
                existing.targetYaw = p.yaw
                existing.animState = p.animState
                existing.characterId = p.characterId
                existing.displayName = p.displayName
                existing.activeEmote = p.activeEmote
                existing.emoteExpiresAt = p.emoteExpiresAt
            }
        }
        remotePlayers.keys.retainAll(activeIds)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        shader = ShaderProgram()
        val world = SchoolWorldBuilder.build(lowPoly = settings.lowPolyMode)
        worldData = world
        characterRenderer.initAllCharacters()
        onWorldBuilt(world)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportW, viewportH)
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 52f, aspect, 0.25f, 220f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.05f)
        lastFrameNs = nowNs
        totalTimeSec += dt

        val s = shader ?: return
        val world = worldData ?: return

        val skyColor = skyColorForPeriod(schoolPeriod)
        GLES20.glClearColor(skyColor[0], skyColor[1], skyColor[2], 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        s.use()
        val lightDir = lightDirForPeriod(schoolPeriod)
        val sunTint = sunTintForPeriod(schoolPeriod)
        val fogEnd = when (settings.graphicsQuality) {
            GraphicsQuality.LOW -> 95f
            GraphicsQuality.MEDIUM -> 135f
            GraphicsQuality.HIGH -> 185f
        }
        GLES20.glUniform3f(s.uLightDir, lightDir[0], lightDir[1], lightDir[2])
        GLES20.glUniform3f(s.uSkyColor, skyColor[0], skyColor[1], skyColor[2])
        GLES20.glUniform3f(s.uFogColor, skyColor[0], skyColor[1], skyColor[2])
        GLES20.glUniform3f(s.uSunTint, sunTint[0], sunTint[1], sunTint[2])
        GLES20.glUniform1f(s.uFogEnd, fogEnd)

        when (screenState) {
            ScreenState.START_MENU -> renderStartMenu(s, world)
            ScreenState.LOBBY -> renderCharacterPreview(s, world)
            ScreenState.GAMEPLAY -> renderGameplay(s, world, dt)
        }
    }

    private fun renderStartMenu(s: ShaderProgram, world: SchoolWorldData) {
        val angle = totalTimeSec * 0.14f
        val eyeX = sin(angle) * 44f
        val eyeZ = 18f + cos(angle) * 34f
        val eyeY = 14f + sin(totalTimeSec * 0.25f) * 2.5f
        Matrix.setLookAtM(viewMatrix, 0, eyeX, eyeY, eyeZ, 0f, 4.5f, 8f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawCampusEnvironment(s, world)
        // Show the 7 friends hanging out on the courtyard steps in the background cinematic!
        val poses = listOf(
            Triple(-5.4f, 0f, 22f), Triple(-3.6f, 0f, 23f), Triple(-1.8f, 0f, 22.5f),
            Triple(0f, 0f, 23.5f), Triple(1.8f, 0f, 22.5f), Triple(3.6f, 0f, 23f), Triple(5.4f, 0f, 22f)
        )
        val ids = listOf("tilak", "shreedhar", "anuj", "chandan", "yuvraj", "ayan", "tejesvini")
        ids.forEachIndexed { idx, id ->
            val (px, py, pz) = poses[idx]
            val anim = if (idx % 3 == 0) AnimationState.WAVE else if (idx % 2 == 0) AnimationState.DANCE else AnimationState.IDLE
            characterRenderer.drawCharacter(s, vpMatrix, id, px, py, pz, 180f, anim, totalTimeSec + idx * 0.7f)
        }
    }

    private fun renderCharacterPreview(s: ShaderProgram, world: SchoolWorldData) {
        // Place turntable in the sunlit courtyard facing the school building
        val px = 0f
        val py = 0.52f
        val pz = 27f
        Matrix.setLookAtM(viewMatrix, 0, 0f, 2.2f, 30.8f, 0f, 1.45f, 27f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawCampusEnvironment(s, world)
        val spinYaw = (totalTimeSec * 28f + previewSpinOffsetDeg) % 360f
        characterRenderer.drawCharacter(
            s, vpMatrix, previewCharacterId, px, py, pz, spinYaw, previewAnimState, totalTimeSec, 1.08f
        )
    }

    private fun renderGameplay(s: ShaderProgram, world: SchoolWorldData, dt: Float) {
        // 1. Update local physics & movement
        val localAnim = updateLocalPlayerPhysics(world, dt)

        // 2. Interpolate remote players
        val nowMs = System.currentTimeMillis()
        remotePlayers.values.forEach { rp ->
            val lerpRate = (dt * 10f).coerceAtMost(1f)
            rp.x = GlMath.lerp(rp.x, rp.targetX, lerpRate)
            rp.y = GlMath.lerp(rp.y, rp.targetY, lerpRate)
            rp.z = GlMath.lerp(rp.z, rp.targetZ, lerpRate)
            rp.yaw = GlMath.lerpAngleDeg(rp.yaw, rp.targetYaw, lerpRate)
            if (rp.activeEmote != null && nowMs > rp.emoteExpiresAt) {
                rp.activeEmote = null
            }
        }

        // 3. Third-person follow camera with wall clipping prevention
        val yawRad = Math.toRadians(camYaw.toDouble())
        val pitchRad = Math.toRadians(camPitch.toDouble())
        val dirX = (sin(yawRad) * cos(pitchRad)).toFloat()
        val dirY = sin(pitchRad).toFloat()
        val dirZ = (cos(yawRad) * cos(pitchRad)).toFloat()

        val targetX = playerX
        val targetY = playerY + 1.45f
        val targetZ = playerZ
        val desiredDist = settings.cameraDistance.coerceIn(4.0f, 12.0f)
        val clippedDist = GlMath.clipCameraDistance(
            targetX, targetY, targetZ, -dirX, dirY, -dirZ, desiredDist, world.colliders
        )
        val goalCamX = targetX - dirX * clippedDist
        val goalCamY = (targetY + dirY * clippedDist).coerceAtLeast(playerY + 0.6f)
        val goalCamZ = targetZ - dirZ * clippedDist
        val camSmooth = (dt * 12f).coerceAtMost(1f)
        smoothCamX = GlMath.lerp(smoothCamX, goalCamX, camSmooth)
        smoothCamY = GlMath.lerp(smoothCamY, goalCamY, camSmooth)
        smoothCamZ = GlMath.lerp(smoothCamZ, goalCamZ, camSmooth)

        Matrix.setLookAtM(viewMatrix, 0, smoothCamX, smoothCamY, smoothCamZ, targetX, targetY, targetZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // 4. Draw world & players
        drawCampusEnvironment(s, world)
        drawDynamicBalls(s, world)

        if (settings.shadowsEnabled) {
            drawShadowDisc(s, world, playerX, playerY, playerZ)
        }
        characterRenderer.drawCharacter(
            s, vpMatrix, localCharacterId, playerX, playerY, playerZ, playerYaw, localAnim, totalTimeSec
        )

        remotePlayers.values.forEach { rp ->
            if (settings.shadowsEnabled) {
                drawShadowDisc(s, world, rp.x, rp.y, rp.z)
            }
            val remoteAnim = if (rp.activeEmote != null && nowMs < rp.emoteExpiresAt) {
                rp.activeEmote!!.animState
            } else rp.animState
            characterRenderer.drawCharacter(
                s, vpMatrix, rp.characterId, rp.x, rp.y, rp.z, rp.yaw, remoteAnim, totalTimeSec
            )
        }

        // 5. Emit HUD snapshot at ~20Hz
        if (nowMs - lastSnapshotEmitMs >= 50L) {
            lastSnapshotEmitMs = nowMs
            val tags = buildList {
                GlMath.projectToScreen(playerX, playerY + 2.15f, playerZ, vpMatrix, viewportW, viewportH)?.let { (sx, sy) ->
                    val badge = if (nowMs < localEmoteExpiresAt) localEmoteBadge else null
                    add(OverheadTag(localPlayerId, localDisplayName, badge, sx, sy, true))
                }
                remotePlayers.forEach { (id, rp) ->
                    GlMath.projectToScreen(rp.x, rp.y + 2.15f, rp.z, vpMatrix, viewportW, viewportH)?.let { (sx, sy) ->
                        val badge = if (nowMs < rp.emoteExpiresAt) rp.activeEmote?.badgeText else null
                        add(OverheadTag(id, rp.displayName, badge, sx, sy, false))
                    }
                }
            }
            val floor = when {
                playerY >= 12.2f -> 3
                playerY >= 7.8f -> 2
                playerY >= 3.5f -> 1
                else -> 0
            }
            val zone = resolveZoneName(world.zones, playerX, playerZ, floor)
            val nearest = findNearestInteractable(world.interactables, playerX, playerY, playerZ)
            onSnapshotUpdate(
                PlayerSnapshot(
                    x = playerX,
                    y = playerY,
                    z = playerZ,
                    yaw = playerYaw,
                    animState = localAnim,
                    floorLevel = floor,
                    currentZoneName = zone,
                    nearestInteractable = nearest,
                    overheadTags = tags
                )
            )
        }
    }

    private fun updateLocalPlayerPhysics(world: SchoolWorldData, dt: Float): AnimationState {
        val nowMs = System.currentTimeMillis()
        if (isSitting) {
            return AnimationState.SIT
        }

        val inputMag = sqrt(moveInputX * moveInputX + moveInputY * moveInputY).coerceAtMost(1f)
        var moving = false
        if (inputMag > 0.08f) {
            moving = true
            val camRad = Math.toRadians(camYaw.toDouble())
            val fwdX = sin(camRad).toFloat()
            val fwdZ = cos(camRad).toFloat()
            val rightX = -cos(camRad).toFloat()
            val rightZ = sin(camRad).toFloat()

            val moveX = fwdX * (-moveInputY) + rightX * moveInputX
            val moveZ = fwdZ * (-moveInputY) + rightZ * moveInputX
            val len = sqrt(moveX * moveX + moveZ * moveZ).coerceAtLeast(0.001f)
            val nx = moveX / len
            val nz = moveZ / len

            val speed = if (isRunning) 8.8f else 4.9f
            playerX = (playerX + nx * speed * dt).coerceIn(-76f, 76f)
            playerZ = (playerZ + nz * speed * dt).coerceIn(-68f, 68f)

            val targetYaw = Math.toDegrees(kotlin.math.atan2(nx.toDouble(), nz.toDouble())).toFloat()
            playerYaw = GlMath.lerpAngleDeg(playerYaw, targetYaw, (dt * 12f).coerceAtMost(1f))

            if (onGround) {
                soundEngine.playFootstep(isRunning)
            }
        }

        // Resolve wall & object collisions
        val (resolvedX, resolvedZ) = GlMath.resolveCircleAabbXZ(
            playerX, playerY, playerZ, 0.42f, 1.7f, world.colliders
        )
        playerX = resolvedX
        playerZ = resolvedZ

        // Determine highest supporting walkable surface under or slightly below player feet
        var groundY = 0f
        for (surf in world.walkableSurfaces) {
            if (playerX in surf.minX..surf.maxX && playerZ in surf.minZ..surf.maxZ) {
                val sy = surf.heightAt(playerX, playerZ)
                if (sy <= playerY + 0.85f && sy > groundY) {
                    groundY = sy
                }
            }
        }

        // Apply gravity
        velY -= 21.5f * dt
        playerY += velY * dt
        if (playerY <= groundY) {
            if (!onGround && velY < -4f) {
                soundEngine.playLand()
            }
            playerY = groundY
            velY = 0f
            onGround = true
        } else {
            onGround = false
        }

        return when {
            !onGround -> AnimationState.JUMP
            moving && isRunning -> AnimationState.RUN
            moving -> AnimationState.WALK
            nowMs < localEmoteExpiresAt && localEmoteAnim != null -> localEmoteAnim!!
            else -> AnimationState.IDLE
        }
    }

    private fun drawCampusEnvironment(s: ShaderProgram, world: SchoolWorldData) {
        // Static campus
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(s.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(s.uMvpMatrix, 1, false, mvpMatrix, 0)
        world.staticMesh.draw(s)

        // Openable Doors
        val doorsState = openDoors
        for (door in world.doors) {
            val isOpen = doorsState.contains(door.id)
            val yaw = if (isOpen) door.openYaw else door.closedYaw
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, door.hingeX, door.hingeY, door.hingeZ)
            Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(s.uModelMatrix, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(s.uMvpMatrix, 1, false, mvpMatrix, 0)
            world.doorUnitMesh.draw(s)
        }

        // Spinning Ceiling Fans
        val fanSpin = (totalTimeSec * 220f) % 360f
        for (fan in world.fans) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, fan.x, fan.y, fan.z)
            Matrix.rotateM(modelMatrix, 0, fanSpin, 0f, 1f, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(s.uModelMatrix, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(s.uMvpMatrix, 1, false, mvpMatrix, 0)
            world.fanMesh.draw(s)
        }

        // Waving Courtyard Flag
        val flagWave = sin(totalTimeSec * 3.5f) * 14f
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, 7.6f, 27f)
        Matrix.rotateM(modelMatrix, 0, flagWave, 0f, 1f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(s.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(s.uMvpMatrix, 1, false, mvpMatrix, 0)
        world.flagMesh.draw(s)

        // Drifting Clouds (disabled only in reduced effects)
        if (!settings.reducedEffects) {
            val cloudPositions = listOf(
                Triple(-45f, 34f, -35f), Triple(10f, 38f, -45f),
                Triple(55f, 33f, 10f), Triple(-20f, 36f, 35f)
            )
            cloudPositions.forEachIndexed { idx, (cx, cy, cz) ->
                val driftX = ((cx + totalTimeSec * (1.2f + idx * 0.25f) + 90f) % 180f) - 90f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, driftX, cy, cz)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES20.glUniformMatrix4fv(s.uModelMatrix, 1, false, modelMatrix, 0)
                GLES20.glUniformMatrix4fv(s.uMvpMatrix, 1, false, mvpMatrix, 0)
                world.cloudMesh.draw(s)
            }
        }
    }

    private fun drawDynamicBalls(s: ShaderProgram, world: SchoolWorldData) {
        // Basketball on court (animated bounce if active!)
        val bPos = basketballInAirPos ?: floatArrayOf(40f, 0.32f + kotlin.math.abs(sin(totalTimeSec * 2.5f)) * 0.35f, 25f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, bPos[0], bPos[1], bPos[2])
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(s.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(s.uMvpMatrix, 1, false, mvpMatrix, 0)
        world.ballOrangeMesh.draw(s)

        // Football on field
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 40f, 0.28f, -7f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(s.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(s.uMvpMatrix, 1, false, mvpMatrix, 0)
        world.ballWhiteMesh.draw(s)
    }

    private fun drawShadowDisc(s: ShaderProgram, world: SchoolWorldData, x: Float, y: Float, z: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y + 0.04f, z)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(s.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(s.uMvpMatrix, 1, false, mvpMatrix, 0)
        world.shadowDiscMesh.draw(s)
    }

    private fun findNearestInteractable(
        list: List<InteractableObject>,
        px: Float, py: Float, pz: Float
    ): InteractableObject? {
        var best: InteractableObject? = null
        var bestDistSq = Float.MAX_VALUE
        for (obj in list) {
            val dx = obj.x - px
            val dy = obj.y - (py + 0.8f)
            val dz = obj.z - pz
            if (kotlin.math.abs(dy) > 2.4f) continue
            val dSq = dx * dx + dz * dz
            if (dSq <= obj.radius * obj.radius && dSq < bestDistSq) {
                bestDistSq = dSq
                best = obj
            }
        }
        return best
    }

    private fun resolveZoneName(zones: List<CampusZone>, x: Float, z: Float, floor: Int): String {
        val exactFloor = zones.firstOrNull {
            it.floor == floor && x in it.minX..it.maxX && z in it.minZ..it.maxZ
        }
        if (exactFloor != null) return exactFloor.name
        val groundMatch = zones.firstOrNull {
            it.floor == 0 && x in it.minX..it.maxX && z in it.minZ..it.maxZ
        }
        return groundMatch?.name ?: "Campus Grounds"
    }

    private fun skyColorForPeriod(period: SchoolPeriod): FloatArray = when (period) {
        SchoolPeriod.MORNING -> floatArrayOf(0.58f, 0.82f, 0.98f)
        SchoolPeriod.ASSEMBLY -> floatArrayOf(0.52f, 0.80f, 0.99f)
        SchoolPeriod.CLASS -> floatArrayOf(0.46f, 0.76f, 0.98f)
        SchoolPeriod.LUNCH -> floatArrayOf(0.54f, 0.82f, 0.98f)
        SchoolPeriod.AFTERNOON -> floatArrayOf(0.84f, 0.78f, 0.68f)
        SchoolPeriod.SCHOOL_ENDING -> floatArrayOf(0.95f, 0.66f, 0.48f)
    }

    private fun sunTintForPeriod(period: SchoolPeriod): FloatArray = when (period) {
        SchoolPeriod.AFTERNOON -> floatArrayOf(1.0f, 0.92f, 0.78f)
        SchoolPeriod.SCHOOL_ENDING -> floatArrayOf(1.0f, 0.78f, 0.56f)
        else -> floatArrayOf(1.0f, 0.98f, 0.92f)
    }

    private fun lightDirForPeriod(period: SchoolPeriod): FloatArray = when (period) {
        SchoolPeriod.MORNING -> floatArrayOf(0.6f, 0.7f, 0.4f)
        SchoolPeriod.ASSEMBLY -> floatArrayOf(0.4f, 0.85f, 0.35f)
        SchoolPeriod.CLASS, SchoolPeriod.LUNCH -> floatArrayOf(0.2f, 0.95f, 0.3f)
        SchoolPeriod.AFTERNOON -> floatArrayOf(-0.5f, 0.7f, 0.4f)
        SchoolPeriod.SCHOOL_ENDING -> floatArrayOf(-0.8f, 0.4f, 0.4f)
    }
}

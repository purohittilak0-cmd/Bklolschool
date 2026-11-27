package com.example.engine

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.model.AnimationState
import com.example.model.CharacterAccessory
import com.example.model.CharacterProfile
import com.example.model.HairStyle
import com.example.model.SchoolCharacters
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class CharacterRigMeshes(
    val headMesh: GpuMesh,
    val torsoMesh: GpuMesh,
    val armMesh: GpuMesh,
    val legMesh: GpuMesh
)

class Character3DRenderer {
    private val rigs = mutableMapOf<String, CharacterRigMeshes>()
    private val modelMatrix = FloatArray(16)
    private val partMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    fun initAllCharacters() {
        rigs.clear()
        for (profile in SchoolCharacters.ALL) {
            rigs[profile.id] = buildCharacterRig(profile)
        }
    }

    private fun buildCharacterRig(p: CharacterProfile): CharacterRigMeshes {
        // 1. HEAD (stylized rounded head + expressive eyes/brows/smile + unique hair + face accessories)
        val headB = MeshBuilder(4096)
        val sk = p.skinColorRgb
        val hr = p.hairColorRgb
        val sec = p.secondaryColorRgb

        headB.addEllipsoid(0f, 0.24f, 0f, 0.24f, 0.25f, 0.23f, 7, 10, sk[0], sk[1], sk[2])
        // Ears
        headB.addSphere(-0.24f, 0.23f, 0f, 0.055f, 4, 6, sk[0] * 0.94f, sk[1] * 0.92f, sk[2] * 0.90f)
        headB.addSphere(0.24f, 0.23f, 0f, 0.055f, 4, 6, sk[0] * 0.94f, sk[1] * 0.92f, sk[2] * 0.90f)
        // Friendly Cartoon Eyes & Brows (+Z is forward)
        headB.addSphere(-0.085f, 0.26f, 0.21f, 0.036f, 4, 6, 0.08f, 0.08f, 0.10f)
        headB.addSphere(0.085f, 0.26f, 0.21f, 0.036f, 4, 6, 0.08f, 0.08f, 0.10f)
        headB.addSphere(-0.075f, 0.27f, 0.238f, 0.012f, 3, 5, 0.98f, 0.98f, 0.98f) // Eye shine
        headB.addSphere(0.095f, 0.27f, 0.238f, 0.012f, 3, 5, 0.98f, 0.98f, 0.98f)
        headB.addBox(-0.085f, 0.32f, 0.22f, 0.09f, 0.024f, 0.02f, hr[0], hr[1], hr[2])
        headB.addBox(0.085f, 0.32f, 0.22f, 0.09f, 0.024f, 0.02f, hr[0], hr[1], hr[2])
        // Nose & Smile
        headB.addSphere(0f, 0.21f, 0.235f, 0.028f, 4, 5, sk[0] * 0.92f, sk[1] * 0.85f, sk[2] * 0.80f)
        headB.addBox(0f, 0.15f, 0.22f, 0.09f, 0.022f, 0.02f, 0.72f, 0.28f, 0.26f)

        // Unique Hairstyle silhouettes
        when (p.hairStyle) {
            HairStyle.SPIKED_SWEEP -> {
                headB.addEllipsoid(0f, 0.39f, -0.02f, 0.25f, 0.14f, 0.24f, 5, 8, hr[0], hr[1], hr[2])
                headB.addRotatedBox(0f, 0.50f, 0.06f, 0.12f, 0.14f, 0.18f, 20f, hr[0], hr[1], hr[2])
                headB.addRotatedBox(-0.10f, 0.48f, 0.02f, 0.10f, 0.12f, 0.14f, -15f, hr[0], hr[1], hr[2])
                headB.addRotatedBox(0.10f, 0.48f, 0.02f, 0.10f, 0.12f, 0.14f, 15f, hr[0], hr[1], hr[2])
            }
            HairStyle.NEAT_PART -> {
                headB.addEllipsoid(0f, 0.37f, -0.02f, 0.25f, 0.14f, 0.24f, 5, 8, hr[0], hr[1], hr[2])
                headB.addBox(-0.06f, 0.42f, 0.09f, 0.22f, 0.09f, 0.15f, hr[0], hr[1], hr[2])
            }
            HairStyle.CURLY_TOP -> {
                for (cx in listOf(-0.13f, 0f, 0.13f)) {
                    for (cz in listOf(-0.08f, 0.04f, 0.12f)) {
                        headB.addSphere(cx, 0.44f, cz, 0.10f, 4, 6, hr[0], hr[1], hr[2])
                    }
                }
                headB.addBox(0f, 0.34f, 0f, 0.50f, 0.055f, 0.48f, sec[0], sec[1], sec[2]) // Headband
            }
            HairStyle.WAVY_FLOW -> {
                headB.addEllipsoid(0f, 0.38f, -0.03f, 0.26f, 0.15f, 0.26f, 5, 8, hr[0], hr[1], hr[2])
                headB.addBox(-0.22f, 0.27f, -0.04f, 0.07f, 0.22f, 0.20f, hr[0], hr[1], hr[2])
                headB.addBox(0.22f, 0.27f, -0.04f, 0.07f, 0.22f, 0.20f, hr[0], hr[1], hr[2])
            }
            HairStyle.HIGH_FADE -> {
                headB.addBox(0f, 0.44f, 0f, 0.32f, 0.14f, 0.36f, hr[0], hr[1], hr[2])
                headB.addCylinder(0f, 0.33f, -0.02f, 0.23f, 0.22f, 0.10f, 8, hr[0] * 1.4f, hr[1] * 1.4f, hr[2] * 1.4f)
            }
            HairStyle.BACKWARDS_CAP -> {
                headB.addEllipsoid(0f, 0.36f, -0.02f, 0.25f, 0.12f, 0.24f, 5, 8, hr[0], hr[1], hr[2])
                headB.addEllipsoid(0f, 0.40f, 0f, 0.26f, 0.13f, 0.25f, 5, 8, p.shirtColorRgb[0], p.shirtColorRgb[1], p.shirtColorRgb[2])
                headB.addBox(0f, 0.38f, -0.26f, 0.24f, 0.04f, 0.18f, sec[0], sec[1], sec[2]) // Backwards brim
            }
            HairStyle.TWIN_BRAIDS -> {
                headB.addEllipsoid(0f, 0.38f, -0.03f, 0.26f, 0.15f, 0.25f, 5, 8, hr[0], hr[1], hr[2])
                headB.addCylinder(-0.24f, 0.14f, -0.08f, 0.055f, 0.035f, 0.34f, 6, hr[0], hr[1], hr[2])
                headB.addCylinder(0.24f, 0.14f, -0.08f, 0.055f, 0.035f, 0.34f, 6, hr[0], hr[1], hr[2])
                headB.addSphere(-0.24f, 0.30f, -0.05f, 0.05f, 4, 5, sec[0], sec[1], sec[2]) // Hairclip
                headB.addSphere(0.24f, 0.30f, -0.05f, 0.05f, 4, 5, sec[0], sec[1], sec[2])
            }
        }

        // Glasses for Shreedhar
        if (p.accessory == CharacterAccessory.GLASSES_SATCHEL) {
            headB.addBox(-0.09f, 0.26f, 0.24f, 0.11f, 0.08f, 0.02f, 0.15f, 0.16f, 0.20f)
            headB.addBox(0.09f, 0.26f, 0.24f, 0.11f, 0.08f, 0.02f, 0.15f, 0.16f, 0.20f)
            headB.addBox(0f, 0.27f, 0.24f, 0.06f, 0.02f, 0.02f, 0.15f, 0.16f, 0.20f)
        }

        // 2. TORSO (Outfit + Collar/Stripe + Backpack/Headphones/Sling)
        val torsoB = MeshBuilder(2048)
        val sh = p.shirtColorRgb
        torsoB.addBox(0f, 0.28f, 0f, 0.46f, 0.56f, 0.26f, sh[0], sh[1], sh[2])
        torsoB.addBox(0f, 0.54f, 0.08f, 0.24f, 0.08f, 0.14f, sec[0], sec[1], sec[2]) // Collar / Accent
        torsoB.addBox(0f, 0.24f, 0.135f, 0.30f, 0.12f, 0.02f, sec[0], sec[1], sec[2]) // Chest stripe
        // Waist / Belt
        torsoB.addBox(0f, 0.02f, 0f, 0.47f, 0.08f, 0.27f, p.pantsColorRgb[0], p.pantsColorRgb[1], p.pantsColorRgb[2])

        when (p.accessory) {
            CharacterAccessory.NAVY_BACKPACK, CharacterAccessory.PASTEL_BACKPACK_CLIPS -> {
                val bpR = if (p.accessory == CharacterAccessory.NAVY_BACKPACK) 0.14f else 0.96f
                val bpG = if (p.accessory == CharacterAccessory.NAVY_BACKPACK) 0.22f else 0.72f
                val bpB = if (p.accessory == CharacterAccessory.NAVY_BACKPACK) 0.44f else 0.84f
                torsoB.addBox(0f, 0.28f, -0.20f, 0.36f, 0.42f, 0.16f, bpR, bpG, bpB)
                torsoB.addBox(0f, 0.18f, -0.29f, 0.24f, 0.18f, 0.05f, sec[0], sec[1], sec[2])
            }
            CharacterAccessory.NECK_HEADPHONES -> {
                torsoB.addBox(-0.18f, 0.56f, 0.06f, 0.08f, 0.12f, 0.10f, 0.15f, 0.15f, 0.18f)
                torsoB.addBox(0.18f, 0.56f, 0.06f, 0.08f, 0.12f, 0.10f, 0.15f, 0.15f, 0.18f)
            }
            CharacterAccessory.SLING_BAG, CharacterAccessory.GLASSES_SATCHEL -> {
                torsoB.addBox(0.24f, 0.12f, -0.08f, 0.10f, 0.24f, 0.24f, 0.42f, 0.26f, 0.14f)
            }
            else -> Unit
        }

        // 3. ARM (Pivot at shoulder Y = 0)
        val armB = MeshBuilder(1024)
        armB.addCylinder(0f, -0.14f, 0f, 0.075f, 0.065f, 0.26f, 7, sh[0], sh[1], sh[2])
        armB.addCylinder(0f, -0.34f, 0f, 0.062f, 0.055f, 0.22f, 7, sk[0], sk[1], sk[2])
        armB.addSphere(0f, -0.47f, 0f, 0.065f, 4, 6, sk[0], sk[1], sk[2])
        if (p.accessory == CharacterAccessory.SPORTS_WRISTBANDS) {
            armB.addCylinder(0f, -0.40f, 0f, 0.066f, 0.066f, 0.06f, 7, sec[0], sec[1], sec[2])
        }

        // 4. LEG (Pivot at hip Y = 0)
        val legB = MeshBuilder(1024)
        val pt = p.pantsColorRgb
        val fw = p.shoeColorRgb
        legB.addCylinder(0f, -0.28f, 0f, 0.095f, 0.075f, 0.56f, 7, pt[0], pt[1], pt[2])
        legB.addBox(0f, -0.60f, 0.05f, 0.15f, 0.12f, 0.25f, fw[0], fw[1], fw[2])

        return CharacterRigMeshes(
            headMesh = headB.build(),
            torsoMesh = torsoB.build(),
            armMesh = armB.build(),
            legMesh = legB.build()
        )
    }

    fun drawCharacter(
        shader: ShaderProgram,
        vpMatrix: FloatArray,
        characterId: String?,
        x: Float,
        y: Float,
        z: Float,
        yawDeg: Float,
        animState: AnimationState,
        timeSec: Float,
        scale: Float = 1f
    ) {
        val profile = SchoolCharacters.byId(characterId)
        val rig = rigs[profile.id] ?: return

        // Compute procedural animation joint angles
        var bobY = 0f
        var torsoPitch = 0f
        var torsoRoll = 0f
        var headYaw = 0f
        var headPitch = 0f
        var leftArmX = 0f
        var rightArmX = 0f
        var leftArmZ = 8f
        var rightArmZ = -8f
        var leftLegX = 0f
        var rightLegX = 0f
        var seatOffsetY = 0f

        when (animState) {
            AnimationState.IDLE -> {
                bobY = sin(timeSec * 2.4f) * 0.02f
                leftArmX = sin(timeSec * 2.4f) * 3f
                rightArmX = -sin(timeSec * 2.4f) * 3f
                headYaw = sin(timeSec * 1.1f) * 7f
            }
            AnimationState.WALK -> {
                val c = timeSec * 8.5f
                bobY = abs(sin(c)) * 0.05f
                leftLegX = sin(c) * 34f
                rightLegX = -sin(c) * 34f
                leftArmX = -sin(c) * 28f
                rightArmX = sin(c) * 28f
                torsoPitch = 4f
            }
            AnimationState.RUN -> {
                val c = timeSec * 13.5f
                bobY = abs(sin(c)) * 0.10f
                leftLegX = sin(c) * 54f
                rightLegX = -sin(c) * 54f
                leftArmX = -sin(c) * 50f
                rightArmX = sin(c) * 50f
                torsoPitch = 12f
            }
            AnimationState.JUMP, AnimationState.LAND -> {
                leftArmX = -35f; rightArmX = -35f
                leftArmZ = 28f; rightArmZ = -28f
                leftLegX = -22f; rightLegX = 18f
                torsoPitch = -5f
            }
            AnimationState.SIT -> {
                seatOffsetY = -0.26f
                leftLegX = -82f; rightLegX = -82f
                leftArmX = -18f; rightArmX = -18f
                headYaw = sin(timeSec * 1.3f) * 8f
            }
            AnimationState.STAND_UP -> {
                bobY = 0.06f
            }
            AnimationState.WAVE -> {
                rightArmZ = -145f + sin(timeSec * 11f) * 18f
                rightArmX = -12f
                headYaw = 10f
            }
            AnimationState.LAUGH -> {
                bobY = abs(sin(timeSec * 12f)) * 0.07f
                torsoPitch = -10f + sin(timeSec * 12f) * 5f
                leftArmX = -35f; rightArmX = -35f
                headPitch = -12f
            }
            AnimationState.CLAP -> {
                val clap = abs(sin(timeSec * 14f))
                leftArmX = -55f; rightArmX = -55f
                leftArmZ = -28f + clap * 22f
                rightArmZ = 28f - clap * 22f
            }
            AnimationState.DANCE -> {
                val d = timeSec * 7.5f
                bobY = abs(sin(d * 2f)) * 0.10f
                torsoRoll = sin(d) * 10f
                leftArmZ = 45f + sin(d) * 55f
                rightArmZ = -45f + sin(d) * 55f
                leftLegX = sin(d) * 22f
                rightLegX = -sin(d) * 22f
            }
            AnimationState.POINT -> {
                rightArmX = -86f
                torsoPitch = 5f
            }
            AnimationState.THINK -> {
                rightArmX = -78f
                rightArmZ = 20f
                headPitch = 10f
                headYaw = -12f
            }
            AnimationState.CHEER -> {
                bobY = abs(sin(timeSec * 9f)) * 0.12f
                leftArmZ = 152f; rightArmZ = -152f
                headPitch = -10f
            }
            AnimationState.SAD -> {
                torsoPitch = 14f
                headPitch = 20f
                leftArmX = 8f; rightArmX = 8f
            }
            AnimationState.CONFUSED -> {
                headYaw = sin(timeSec * 3f) * 22f
                torsoRoll = 6f
                rightArmZ = -60f
            }
            AnimationState.FACEPALM -> {
                rightArmX = -115f
                rightArmZ = 24f
                headPitch = 15f
            }
            AnimationState.THUMBS_UP -> {
                rightArmX = -68f
                rightArmZ = -18f
                headYaw = 8f
            }
        }

        // Base character transform
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y + bobY + seatOffsetY, z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, scale, scale, scale)

        // Hip height = 0.66f
        // Left & Right Legs
        drawPart(shader, vpMatrix, rig.legMesh, -0.12f, 0.66f, 0f, leftLegX, 0f, 0f)
        drawPart(shader, vpMatrix, rig.legMesh, 0.12f, 0.66f, 0f, rightLegX, 0f, 0f)

        // Torso
        val torsoBase = FloatArray(16)
        Matrix.translateM(torsoBase, 0, modelMatrix, 0, 0f, 0.66f, 0f)
        Matrix.rotateM(torsoBase, 0, torsoPitch, 1f, 0f, 0f)
        Matrix.rotateM(torsoBase, 0, torsoRoll, 0f, 0f, 1f)
        submitMesh(shader, vpMatrix, torsoBase, rig.torsoMesh)

        // Head attached to torso top (Y = 0.58)
        Matrix.translateM(partMatrix, 0, torsoBase, 0, 0f, 0.58f, 0f)
        Matrix.rotateM(partMatrix, 0, headYaw, 0f, 1f, 0f)
        Matrix.rotateM(partMatrix, 0, headPitch, 1f, 0f, 0f)
        submitMesh(shader, vpMatrix, partMatrix, rig.headMesh)

        // Left & Right Arms attached to shoulders
        Matrix.translateM(partMatrix, 0, torsoBase, 0, -0.29f, 0.51f, 0f)
        Matrix.rotateM(partMatrix, 0, leftArmX, 1f, 0f, 0f)
        Matrix.rotateM(partMatrix, 0, leftArmZ, 0f, 0f, 1f)
        submitMesh(shader, vpMatrix, partMatrix, rig.armMesh)

        Matrix.translateM(partMatrix, 0, torsoBase, 0, 0.29f, 0.51f, 0f)
        Matrix.rotateM(partMatrix, 0, rightArmX, 1f, 0f, 0f)
        Matrix.rotateM(partMatrix, 0, rightArmZ, 0f, 0f, 1f)
        submitMesh(shader, vpMatrix, partMatrix, rig.armMesh)
    }

    private fun drawPart(
        shader: ShaderProgram,
        vpMatrix: FloatArray,
        mesh: GpuMesh,
        lx: Float, ly: Float, lz: Float,
        rx: Float, ry: Float, rz: Float
    ) {
        Matrix.translateM(partMatrix, 0, modelMatrix, 0, lx, ly, lz)
        if (rx != 0f) Matrix.rotateM(partMatrix, 0, rx, 1f, 0f, 0f)
        if (ry != 0f) Matrix.rotateM(partMatrix, 0, ry, 0f, 1f, 0f)
        if (rz != 0f) Matrix.rotateM(partMatrix, 0, rz, 0f, 0f, 1f)
        submitMesh(shader, vpMatrix, partMatrix, mesh)
    }

    private fun submitMesh(
        shader: ShaderProgram,
        vpMatrix: FloatArray,
        worldM: FloatArray,
        mesh: GpuMesh
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, worldM, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, worldM, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        mesh.draw(shader)
    }
}

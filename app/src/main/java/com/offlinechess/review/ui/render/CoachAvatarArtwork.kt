package com.offlinechess.review.ui.render

/**
 * Dynamic reaction states for the Game Review coach portrait, synced to Stockfish 19's
 * move classification and commentary tone.
 */
enum class CoachMood {
    NEUTRAL,
    EXCITED,    // Brilliant (!!), Great (!)
    CONFIDENT,  // Best (★), Excellent, Good, Book
    SKEPTICAL,  // Inaccuracy (?!), Mistake (?), Miss (✕)
    SHOCKED     // Blunder (??)
}

/**
 * Modern editorial cartoon portrait vector artwork inspired by chess creator Levy Rozman
 * (GothamChess), authored in a 100×114 coordinate frame onto platform-neutral [RenderSurface].
 *
 * Supports smooth interpolated micro-transitions via [excitement], [skepticism], and [blink]
 * parameters so stepping through moves feels lively and expressive.
 */
object CoachAvatarArtwork {

    const val VIEW_W = 100f
    const val VIEW_H = 114f

    fun drawPortrait(
        s: RenderSurface,
        mood: CoachMood,
        blinkAmount: Float = 0f // 0 = eyes open, 1 = closed blink
    ) {
        val blink = blinkAmount.coerceIn(0f, 1f)

        // 1. Subtle mood-tinted studio portrait medallion backdrop
        drawBackdropMedallion(s, mood)

        // 2. Back hair volume behind ears/temples
        drawHairBack(s)

        // 3. Relaxed shoulders & sleek dark casual crewneck hoodie
        drawShouldersAndHoodie(s)

        // 4. Anatomical neck & soft cast chin shadow
        drawNeck(s)

        // 5. Ears with subtle inner contour
        drawEars(s)

        // 6. Sculpted face & jawline with warm studio shading
        drawFace(s, mood)

        // 7. Neatly trimmed short beard & mustache
        drawBeardAndMustache(s, mood)

        // 8. Expressive mouth synced to mood
        drawMouth(s, mood)

        // 9. Sculpted nose bridge & soft tip highlight
        drawNose(s)

        // 10. Expressive eyes & eyebrows synced to mood
        drawEyesAndBrows(s, mood, blink)

        // 11. Textured dark brown hair swept naturally upward & forward
        drawHairFront(s)

        // 12. Modern thin-framed dark glasses with subtle coated lens reflections
        drawGlasses(s)

        // 13. Subtle editorial reaction accents (sparkles for Brilliant/Great, shock ticks for Blunder)
        drawMoodAccents(s, mood)
    }

    private fun drawBackdropMedallion(s: RenderSurface, mood: CoachMood) {
        val (glowCore, ringTint) = when (mood) {
            CoachMood.EXCITED -> 0xFF28CFC7.toInt() to 0xFFEAC870.toInt()
            CoachMood.CONFIDENT -> 0xFF7CB342.toInt() to 0xFFD9B668.toInt()
            CoachMood.SKEPTICAL -> 0xFFE09F3E.toInt() to 0xFFE6A94C.toInt()
            CoachMood.SHOCKED -> 0xFFD64541.toInt() to 0xFFE55955.toInt()
            CoachMood.NEUTRAL -> 0xFFCFA85A.toInt() to 0xFF9C8966.toInt()
        }

        // Soft circular studio portrait backing centered behind torso & head
        val disc = VPath.circle(50f, 64f, 44f)
        s.fill(
            disc,
            VPaint.Radial(
                cx = 50f, cy = 54f, radius = 44f,
                colors = intArrayOf(
                    Argb.withAlpha(glowCore, 0.30f),
                    0xFF24211D.toInt(),
                    0xFF171513.toInt()
                ),
                stops = floatArrayOf(0f, 0.62f, 1f)
            )
        )
        s.stroke(disc, 1.5f, VPaint.Solid(Argb.withAlpha(ringTint, 0.45f)))
    }

    private fun drawHairBack(s: RenderSurface) {
        val backHair = VPath().apply {
            moveTo(22.5f, 47f)
            cubicTo(19.5f, 34f, 22.5f, 18f, 34.5f, 12.5f)
            cubicTo(45f, 7.5f, 61f, 8.2f, 70.5f, 14.5f)
            cubicTo(78.5f, 20f, 80.5f, 34f, 77.5f, 47f)
            lineTo(72f, 52f)
            lineTo(28f, 52f)
            close()
        }
        s.fill(
            backHair,
            VPaint.Linear(
                22f, 10f, 78f, 50f,
                intArrayOf(0xFF332119.toInt(), 0xFF231610.toInt(), 0xFF170E0A.toInt()),
                floatArrayOf(0f, 0.55f, 1f)
            )
        )
    }

    private fun drawShouldersAndHoodie(s: RenderSurface) {
        // Sleek dark obsidian-slate casual hoodie / crewneck silhouette
        val torso = VPath().apply {
            moveTo(6.5f, 114f)
            cubicTo(8.5f, 94.5f, 16.5f, 83.5f, 32.5f, 79.5f)
            lineTo(39.5f, 77.8f)
            lineTo(60.5f, 77.8f)
            lineTo(67.5f, 79.5f)
            cubicTo(83.5f, 83.5f, 91.5f, 94.5f, 93.5f, 114f)
            close()
        }
        s.fill(
            torso,
            VPaint.Linear(
                10f, 80f, 90f, 112f,
                intArrayOf(
                    0xFF343842.toInt(),
                    0xFF252830.toInt(),
                    0xFF181A20.toInt(),
                    0xFF22252D.toInt()
                ),
                floatArrayOf(0f, 0.34f, 0.78f, 1f)
            )
        )

        // Subtle left-shoulder studio rim light & hoodie drape pleats clipped to torso
        s.save()
        s.clipPath(torso)
        val leftRim = VPath().apply {
            moveTo(9f, 114f)
            cubicTo(11f, 95f, 19f, 84.5f, 34f, 80.8f)
            lineTo(37f, 83.5f)
            cubicTo(24f, 87.5f, 17f, 97f, 15.5f, 114f)
            close()
        }
        s.fill(leftRim, VPaint.Solid(Argb.withAlpha(0xFF8EA0BD.toInt(), 0.14f)))

        // Subtle shoulder seam & drape lines
        val leftPleat = VPath().apply {
            moveTo(27f, 95f)
            quadTo(25f, 104f, 26.5f, 114f)
        }
        val rightPleat = VPath().apply {
            moveTo(73f, 95f)
            quadTo(75f, 104f, 73.5f, 114f)
        }
        s.stroke(leftPleat, 1.5f, VPaint.Solid(Argb.withAlpha(0xFF0A0B0E.toInt(), 0.45f)))
        s.stroke(rightPleat, 1.5f, VPaint.Solid(Argb.withAlpha(0xFF0A0B0E.toInt(), 0.45f)))

        // Relaxed hoodie back-collar fold wrapping behind the neck
        val hoodFold = VPath().apply {
            moveTo(31.5f, 79.2f)
            cubicTo(36f, 86.5f, 43f, 90.2f, 50f, 90.2f)
            cubicTo(57f, 90.2f, 64f, 86.5f, 68.5f, 79.2f)
            cubicTo(65f, 76.2f, 61.5f, 75.2f, 58f, 75.8f)
            lineTo(42f, 75.8f)
            cubicTo(38.5f, 75.2f, 35f, 76.2f, 31.5f, 79.2f)
            close()
        }
        s.fill(
            hoodFold,
            VPaint.Linear(
                32f, 77f, 68f, 90f,
                intArrayOf(0xFF3A3F4A.toInt(), 0xFF282B34.toInt(), 0xFF1A1C22.toInt()),
                floatArrayOf(0f, 0.5f, 1f)
            )
        )
        s.stroke(hoodFold, 1.3f, VPaint.Solid(0xFF121418.toInt()))

        // Inner crewneck shadow hollow
        val neckHollow = VPath().apply {
            moveTo(37.5f, 78.2f)
            cubicTo(40.5f, 84.8f, 45.2f, 87.2f, 50f, 87.2f)
            cubicTo(54.8f, 87.2f, 59.5f, 84.8f, 62.5f, 78.2f)
            close()
        }
        s.fill(neckHollow, VPaint.Solid(0xFF101216.toInt()))

        // Subtle modern hoodie drawstrings
        val leftCord = VPath().apply {
            moveTo(43.2f, 86.8f)
            quadTo(41.8f, 97f, 42.5f, 106.5f)
        }
        val rightCord = VPath().apply {
            moveTo(56.8f, 86.8f)
            quadTo(58.2f, 97f, 57.5f, 106.5f)
        }
        s.stroke(leftCord, 1.35f, VPaint.Solid(0xFF474C59.toInt()))
        s.stroke(rightCord, 1.35f, VPaint.Solid(0xFF474C59.toInt()))
        // Tiny metallic aglets
        s.line(42.5f, 105.0f, 42.5f, 107.6f, 1.6f, 0xFFD0B172.toInt())
        s.line(57.5f, 105.0f, 57.5f, 107.6f, 1.6f, 0xFFD0B172.toInt())

        s.restore()
        s.stroke(torso, 1.6f, VPaint.Solid(0xFF101114.toInt()))
    }

    private fun drawNeck(s: RenderSurface) {
        val neck = VPath().apply {
            moveTo(40.2f, 66.5f)
            lineTo(59.8f, 66.5f)
            lineTo(61.2f, 79.8f)
            cubicTo(58.0f, 84.8f, 54.0f, 86.4f, 50f, 86.4f)
            cubicTo(46.0f, 86.4f, 42.0f, 84.8f, 38.8f, 79.8f)
            close()
        }
        s.fill(
            neck,
            VPaint.Linear(
                39f, 72f, 61f, 72f,
                intArrayOf(0xFFE7B697.toInt(), 0xFFF0C2A4.toInt(), 0xFFD49D7E.toInt()),
                floatArrayOf(0f, 0.35f, 1f)
            )
        )
        // Soft cast shadow from chin/jaw onto upper neck
        s.save()
        s.clipPath(neck)
        val chinShadow = VPath.ellipse(50f, 71.5f, 13.5f, 6.2f)
        s.fill(chinShadow, VPaint.Solid(Argb.withAlpha(0xFF7B442C.toInt(), 0.34f)))
        s.restore()
        s.stroke(neck, 1.35f, VPaint.Solid(0xFF4B2E22.toInt()))
    }

    private fun drawEars(s: RenderSurface) {
        // Left ear
        val leftEar = VPath().apply {
            moveTo(27.2f, 44.5f)
            cubicTo(22.2f, 44.2f, 21.0f, 50.2f, 22.8f, 54.8f)
            cubicTo(24.0f, 57.6f, 26.8f, 58.2f, 28.4f, 56.5f)
            close()
        }
        s.fill(
            leftEar,
            VPaint.Linear(
                21f, 46f, 28f, 56f,
                intArrayOf(0xFFF1C2A4.toInt(), 0xFFD9A382.toInt()),
                floatArrayOf(0f, 1f)
            )
        )
        s.stroke(leftEar, 1.35f, VPaint.Solid(0xFF4B2E22.toInt()))
        val leftInner = VPath().apply {
            moveTo(26.2f, 47.6f)
            quadTo(23.8f, 50.8f, 25.8f, 54.2f)
        }
        s.stroke(leftInner, 1.05f, VPaint.Solid(Argb.withAlpha(0xFF8C5338.toInt(), 0.65f)))

        // Right ear
        val rightEar = VPath().apply {
            moveTo(72.8f, 44.5f)
            cubicTo(77.8f, 44.2f, 79.0f, 50.2f, 77.2f, 54.8f)
            cubicTo(76.0f, 57.6f, 73.2f, 58.2f, 71.6f, 56.5f)
            close()
        }
        s.fill(
            rightEar,
            VPaint.Linear(
                72f, 46f, 79f, 56f,
                intArrayOf(0xFFDDA787.toInt(), 0xFFC78F6F.toInt()),
                floatArrayOf(0f, 1f)
            )
        )
        s.stroke(rightEar, 1.35f, VPaint.Solid(0xFF4B2E22.toInt()))
        val rightInner = VPath().apply {
            moveTo(73.8f, 47.6f)
            quadTo(76.2f, 50.8f, 74.2f, 54.2f)
        }
        s.stroke(rightInner, 1.05f, VPaint.Solid(Argb.withAlpha(0xFF8C5338.toInt(), 0.65f)))
    }

    private fun drawFace(s: RenderSurface, mood: CoachMood) {
        // Balanced editorial male portrait head & tapered jaw
        val face = VPath().apply {
            moveTo(27.0f, 41.5f)
            cubicTo(26.8f, 27.5f, 35.5f, 20.5f, 50.0f, 20.5f)
            cubicTo(64.5f, 20.5f, 73.2f, 27.5f, 73.0f, 41.5f)
            cubicTo(72.9f, 51.5f, 71.2f, 59.5f, 66.2f, 65.8f)
            cubicTo(61.5f, 71.2f, 55.8f, 74.2f, 50.0f, 74.2f)
            cubicTo(44.2f, 74.2f, 38.5f, 71.2f, 33.8f, 65.8f)
            cubicTo(28.8f, 59.5f, 27.1f, 51.5f, 27.0f, 41.5f)
            close()
        }

        // Layered studio key-to-core skin lighting
        s.fill(
            face,
            VPaint.Linear(
                27f, 36f, 73f, 58f,
                intArrayOf(
                    0xFFF8D6BE.toInt(),
                    0xFFF4C8AB.toInt(),
                    0xFFE7B393.toInt(),
                    0xFFD49C7B.toInt()
                ),
                floatArrayOf(0f, 0.34f, 0.72f, 1f)
            )
        )

        s.save()
        s.clipPath(face)

        // Forehead ambient shadow cast beneath forward-swept hair
        val hairShadow = VPath().apply {
            moveTo(24f, 20f)
            lineTo(76f, 20f)
            lineTo(76f, 34.5f)
            cubicTo(65f, 31.5f, 56f, 33.8f, 47f, 32.5f)
            cubicTo(39f, 31.5f, 31f, 34.2f, 24f, 35.5f)
            close()
        }
        s.fill(hairShadow, VPaint.Solid(Argb.withAlpha(0xFF8C5134.toInt(), 0.22f)))

        // Subtle warm cheekbone blush (slightly livelier when Excited or Shocked)
        val blushAlpha = when (mood) {
            CoachMood.EXCITED -> 0.24f
            CoachMood.SHOCKED -> 0.20f
            else -> 0.14f
        }
        val blushColor = Argb.withAlpha(0xFFDF735E.toInt(), blushAlpha)
        s.fill(VPath.ellipse(34.5f, 52.8f, 5.8f, 3.2f), VPaint.Solid(blushColor))
        s.fill(VPath.ellipse(65.5f, 52.8f, 5.8f, 3.2f), VPaint.Solid(blushColor))

        // Forehead & left cheek specular warmth
        s.fill(
            VPath.ellipse(41.5f, 33.5f, 9.5f, 4.0f),
            VPaint.Solid(Argb.withAlpha(0xFFFFF5EB.toInt(), 0.26f))
        )

        s.restore()
        s.stroke(face, 1.55f, VPaint.Solid(0xFF472C20.toInt()))
    }

    private fun drawBeardAndMustache(s: RenderSurface, mood: CoachMood) {
        // 1. Soft upper-cheek stubble blend so the short beard feels natural & groomed
        val stubble = VPath().apply {
            moveTo(27.5f, 49.0f)
            cubicTo(29.8f, 57.5f, 35.8f, 62.5f, 43.0f, 61.8f)
            cubicTo(46.2f, 59.5f, 53.8f, 59.5f, 57.0f, 61.8f)
            cubicTo(64.2f, 62.5f, 70.2f, 57.5f, 72.5f, 49.0f)
            cubicTo(71.6f, 59.2f, 68.5f, 65.5f, 63.5f, 69.8f)
            cubicTo(58.5f, 73.4f, 54.0f, 74.6f, 50.0f, 74.6f)
            cubicTo(46.0f, 74.6f, 41.5f, 73.4f, 36.5f, 69.8f)
            cubicTo(31.5f, 65.5f, 28.4f, 59.2f, 27.5f, 49.0f)
            close()
        }
        s.fill(stubble, VPaint.Solid(Argb.withAlpha(0xFF3E291F.toInt(), 0.34f)))

        // 2. Main neatly trimmed short boxed beard hugging jaw & chin
        val chinDrop = if (mood == CoachMood.SHOCKED) 1.5f else 0f
        val beard = VPath().apply {
            moveTo(28.0f, 51.5f)
            cubicTo(31.2f, 59.2f, 36.8f, 62.4f, 41.8f, 61.8f)
            // Mustache upper arch
            cubicTo(44.2f, 58.2f, 47.2f, 57.4f, 50.0f, 58.2f)
            cubicTo(52.8f, 57.4f, 55.8f, 58.2f, 58.2f, 61.8f)
            cubicTo(63.2f, 62.4f, 68.8f, 59.2f, 72.0f, 51.5f)
            cubicTo(71.5f, 60.2f, 68.2f, 66.2f, 63.2f, 70.2f)
            cubicTo(58.2f, 73.8f, 54.2f, 75.0f + chinDrop, 50.0f, 75.0f + chinDrop)
            cubicTo(45.8f, 75.0f + chinDrop, 41.8f, 73.8f, 36.8f, 70.2f)
            cubicTo(31.8f, 66.2f, 28.5f, 60.2f, 28.0f, 51.5f)
            close()
        }
        s.fill(
            beard,
            VPaint.Linear(
                28f, 56f, 72f, 74f,
                intArrayOf(0xFF473025.toInt(), 0xFF36231B.toInt(), 0xFF261812.toInt()),
                floatArrayOf(0f, 0.52f, 1f)
            )
        )
        // Subtle texture strokes on beard cheeks/chin
        s.line(35.0f, 64.5f, 38.5f, 68.0f, 0.9f, Argb.withAlpha(0xFF5D4032.toInt(), 0.55f))
        s.line(65.0f, 64.5f, 61.5f, 68.0f, 0.9f, Argb.withAlpha(0xFF21140E.toInt(), 0.55f))

        // Clean sculpted skin aperture around the mouth inside the goatee/mustache
        val mouthCutout = when (mood) {
            CoachMood.SHOCKED -> VPath.ellipse(50f, 64.8f, 6.8f, 4.4f)
            CoachMood.EXCITED -> VPath.ellipse(50f, 64.2f, 8.2f, 4.2f)
            else -> VPath.ellipse(50f, 64.0f, 7.6f, 3.2f)
        }
        s.fill(mouthCutout, VPaint.Solid(0xFFECBC9E.toInt()))

        // Crisp trimmed mustache curve directly above the mouth
        val mustache = VPath().apply {
            moveTo(41.2f, 62.6f)
            cubicTo(43.2f, 58.6f, 47.0f, 58.2f, 50.0f, 59.4f)
            cubicTo(53.0f, 58.2f, 56.8f, 58.6f, 58.8f, 62.6f)
            cubicTo(55.5f, 61.2f, 52.4f, 61.2f, 50.0f, 61.8f)
            cubicTo(47.6f, 61.2f, 44.5f, 61.2f, 41.2f, 62.6f)
            close()
        }
        s.fill(mustache, VPaint.Solid(0xFF2E1D16.toInt()))

        // Subtle soul-patch accent right below lower lip
        if (mood != CoachMood.SHOCKED) {
            val soulPatch = VPath.ellipse(50f, 68.6f, 2.3f, 1.4f)
            s.fill(soulPatch, VPaint.Solid(0xFF2C1C15.toInt()))
        }
    }

    private fun drawMouth(s: RenderSurface, mood: CoachMood) {
        when (mood) {
            CoachMood.EXCITED -> {
                // Big charismatic GothamChess excited grin!
                val mouth = VPath().apply {
                    moveTo(41.8f, 62.6f)
                    quadTo(50.0f, 63.4f, 58.2f, 62.6f)
                    cubicTo(57.4f, 67.8f, 54.0f, 69.2f, 50.0f, 69.2f)
                    cubicTo(46.0f, 69.2f, 42.6f, 67.8f, 41.8f, 62.6f)
                    close()
                }
                s.fill(mouth, VPaint.Solid(0xFF6B2326.toInt()))
                // Bright upper teeth bar
                s.save()
                s.clipPath(mouth)
                val teeth = VPath.roundRect(42.5f, 62.2f, 57.5f, 65.4f, 1.2f)
                s.fill(teeth, VPaint.Solid(0xFFFFFDF8.toInt()))
                val tongue = VPath.ellipse(50f, 69.0f, 4.6f, 2.2f)
                s.fill(tongue, VPaint.Solid(0xFFC45B5E.toInt()))
                s.restore()
                s.stroke(mouth, 1.15f, VPaint.Solid(0xFF361717.toInt()))
            }

            CoachMood.CONFIDENT -> {
                // Charismatic asymmetrical knowing smirk (raised right corner)
                val smirk = VPath().apply {
                    moveTo(43.2f, 64.4f)
                    cubicTo(47.2f, 65.4f, 53.0f, 65.0f, 57.4f, 62.2f)
                }
                // Subtle bright tooth glint under upper smirk line
                val glint = VPath().apply {
                    moveTo(46.5f, 64.4f)
                    quadTo(52.2f, 64.2f, 56.2f, 62.5f)
                    quadTo(53.0f, 66.2f, 46.5f, 64.4f)
                    close()
                }
                s.fill(glint, VPaint.Solid(0xFFFAF6EE.toInt()))
                s.stroke(smirk, 1.65f, VPaint.Solid(0xFF3E1F1A.toInt()))
                // Corner dimple tick
                s.line(57.0f, 61.5f, 58.2f, 62.8f, 0.95f, Argb.withAlpha(0xFF4B2820.toInt(), 0.7f))
            }

            CoachMood.SKEPTICAL -> {
                // Wry skeptical sideways frown ("Are we really doing this?")
                val wry = VPath().apply {
                    moveTo(43.6f, 65.2f)
                    cubicTo(47.2f, 63.8f, 51.8f, 63.6f, 56.2f, 65.4f)
                }
                s.stroke(wry, 1.65f, VPaint.Solid(0xFF47251D.toInt()))
                // Subtle lower lip shadow
                s.line(47.5f, 66.8f, 52.5f, 66.8f, 0.95f, Argb.withAlpha(0xFF8C5138.toInt(), 0.5f))
            }

            CoachMood.SHOCKED -> {
                // Exasperated blunder jaw-drop grimace ("THE ROOOOOK!!")
                val gasp = VPath().apply {
                    moveTo(44.2f, 64.2f)
                    cubicTo(45.2f, 61.8f, 54.8f, 61.8f, 55.8f, 64.2f)
                    cubicTo(56.6f, 67.8f, 53.8f, 69.6f, 50.0f, 69.6f)
                    cubicTo(46.2f, 69.6f, 43.4f, 67.8f, 44.2f, 64.2f)
                    close()
                }
                s.fill(gasp, VPaint.Solid(0xFF4E1A1E.toInt()))
                s.save()
                s.clipPath(gasp)
                val upperTeeth = VPath.roundRect(45.0f, 61.8f, 55.0f, 64.0f, 0.9f)
                s.fill(upperTeeth, VPaint.Solid(0xFFFFFBF4.toInt()))
                s.restore()
                s.stroke(gasp, 1.25f, VPaint.Solid(0xFF2B1113.toInt()))
            }

            CoachMood.NEUTRAL -> {
                // Warm charismatic teaching smile
                val smile = VPath().apply {
                    moveTo(43.2f, 63.6f)
                    cubicTo(46.2f, 66.4f, 53.8f, 66.4f, 56.8f, 63.6f)
                }
                val teethPeek = VPath().apply {
                    moveTo(44.6f, 63.8f)
                    quadTo(50.0f, 66.0f, 55.4f, 63.8f)
                    quadTo(50.0f, 64.6f, 44.6f, 63.8f)
                    close()
                }
                s.fill(teethPeek, VPaint.Solid(0xFFFFFDF8.toInt()))
                s.stroke(smile, 1.6f, VPaint.Solid(0xFF3E1F1A.toInt()))
            }
        }
    }

    private fun drawNose(s: RenderSurface) {
        // Subtle editorial nasal bridge shadow on right flank + soft sculpted nose tip
        val noseShadow = VPath().apply {
            moveTo(50.8f, 42.5f)
            lineTo(52.4f, 51.8f)
            cubicTo(53.0f, 53.8f, 51.6f, 55.4f, 49.4f, 55.2f)
            cubicTo(48.0f, 55.0f, 47.0f, 54.4f, 46.8f, 53.6f)
        }
        s.stroke(noseShadow, 1.35f, VPaint.Solid(Argb.withAlpha(0xFF9A6044.toInt(), 0.72f)))

        // Warm nose-tip specular dot
        s.fill(
            VPath.ellipse(49.2f, 52.6f, 2.0f, 1.3f),
            VPaint.Solid(Argb.withAlpha(0xFFFFF2E6.toInt(), 0.45f))
        )
    }

    private fun drawEyesAndBrows(s: RenderSurface, mood: CoachMood, blink: Float) {
        val leftCx = 39.2f
        val rightCx = 60.8f
        val eyeCy = 44.2f

        val eyeHeightScale = when (mood) {
            CoachMood.EXCITED -> 1.15f
            CoachMood.SHOCKED -> 1.24f
            CoachMood.SKEPTICAL -> 0.84f
            CoachMood.CONFIDENT -> 0.92f
            CoachMood.NEUTRAL -> 1.0f
        } * (1f - blink * 0.88f)

        val pupilScale = when (mood) {
            CoachMood.SHOCKED -> 0.76f  // classic shocked wide-eye pinpoint pupil!
            CoachMood.EXCITED -> 1.08f
            else -> 1.0f
        }

        // Draw each eye (sclera, warm hazel-brown iris, pupil, specular catchlight, upper lid)
        for ((idx, cx) in floatArrayOf(leftCx, rightCx).withIndex()) {
            val rx = 4.6f
            val ry = (3.4f * eyeHeightScale).coerceAtLeast(0.6f)

            if (blink > 0.75f) {
                val closedLid = VPath().apply {
                    moveTo(cx - rx, eyeCy)
                    quadTo(cx, eyeCy + 1.4f, cx + rx, eyeCy)
                }
                s.stroke(closedLid, 1.55f, VPaint.Solid(0xFF2A1B14.toInt()))
            } else {
                val sclera = VPath.ellipse(cx, eyeCy, rx, ry)
                s.fill(sclera, VPaint.Solid(0xFFFFFDF9.toInt()))

                s.save()
                s.clipPath(sclera)
                // Gaze subtly shifts toward speech bubble on the right for charismatic connection!
                val gazeDx = when (mood) {
                    CoachMood.SKEPTICAL -> 0.65f
                    CoachMood.CONFIDENT -> 0.45f
                    else -> 0.30f
                }
                val irisR = 2.45f * pupilScale
                s.fill(VPath.circle(cx + gazeDx, eyeCy + 0.1f, irisR), VPaint.Solid(0xFF422A1E.toInt()))
                s.fill(VPath.circle(cx + gazeDx, eyeCy + 0.1f, irisR * 0.56f), VPaint.Solid(0xFF150E0B.toInt()))
                // Crisp dual catchlights bring the portrait alive
                s.fill(
                    VPath.circle(cx + gazeDx - 0.85f, eyeCy - 0.85f, 0.85f),
                    VPaint.Solid(0xFFFFFFFF.toInt())
                )
                s.fill(
                    VPath.circle(cx + gazeDx + 0.75f, eyeCy + 0.75f, 0.42f),
                    VPaint.Solid(Argb.withAlpha(0xFFFFFFFF.toInt(), 0.75f))
                )

                // On skeptical mood, lower upper eyelid slightly for sharp analytical look
                if (mood == CoachMood.SKEPTICAL && idx == 0) {
                    val lidCover = VPath.roundRect(cx - rx - 1f, eyeCy - ry - 1f, cx + rx + 1f, eyeCy - ry * 0.25f, 0f)
                    s.fill(lidCover, VPaint.Solid(0xFFEDBC9D.toInt()))
                }
                s.restore()

                // Crisp upper lash line
                val upperLid = VPath().apply {
                    moveTo(cx - rx - 0.3f, eyeCy + 0.2f)
                    cubicTo(cx - rx * 0.5f, eyeCy - ry * 1.12f, cx + rx * 0.5f, eyeCy - ry * 1.12f, cx + rx + 0.3f, eyeCy + 0.2f)
                }
                s.stroke(upperLid, 1.55f, VPaint.Solid(0xFF241712.toInt()))
            }
        }

        // Expressive dark brown eyebrows driven by mood
        val browColor = 0xFF2E1E17.toInt()
        val leftBrow = VPath()
        val rightBrow = VPath()
        when (mood) {
            CoachMood.EXCITED -> {
                // Both brows arched high in genuine excitement!
                leftBrow.moveTo(32.5f, 36.2f).quadTo(39.0f, 32.0f, 45.2f, 34.8f)
                rightBrow.moveTo(54.8f, 34.8f).quadTo(61.0f, 32.0f, 67.5f, 36.2f)
            }
            CoachMood.CONFIDENT -> {
                // Left brow relaxed, right brow subtly arched with charismatic swagger
                leftBrow.moveTo(32.6f, 37.8f).quadTo(39.0f, 35.8f, 45.0f, 37.4f)
                rightBrow.moveTo(55.0f, 36.6f).quadTo(61.2f, 33.4f, 67.6f, 36.4f)
            }
            CoachMood.SKEPTICAL -> {
                // Iconic GothamChess skeptical brow: left brow flat/furrowed, right brow arched HIGH!
                leftBrow.moveTo(32.5f, 38.2f).quadTo(39.0f, 37.8f, 45.4f, 39.2f)
                rightBrow.moveTo(54.8f, 36.4f).quadTo(61.2f, 31.8f, 67.8f, 35.2f)
            }
            CoachMood.SHOCKED -> {
                // Both brows shot way up & slightly pinched inward in total disbelief
                leftBrow.moveTo(32.2f, 35.8f).quadTo(38.5f, 31.4f, 45.0f, 33.0f)
                rightBrow.moveTo(55.0f, 33.0f).quadTo(61.5f, 31.4f, 67.8f, 35.8f)
            }
            CoachMood.NEUTRAL -> {
                leftBrow.moveTo(32.8f, 37.4f).quadTo(39.0f, 35.2f, 45.0f, 36.8f)
                rightBrow.moveTo(55.0f, 36.8f).quadTo(61.0f, 35.2f, 67.2f, 37.4f)
            }
        }
        s.stroke(leftBrow, 2.35f, VPaint.Solid(browColor))
        s.stroke(rightBrow, 2.35f, VPaint.Solid(browColor))
    }

    private fun drawHairFront(s: RenderSurface) {
        // Tapered side fades hugging temples
        val leftSideburn = VPath().apply {
            moveTo(25.2f, 33.5f)
            lineTo(29.2f, 33.5f)
            lineTo(29.0f, 48.0f)
            lineTo(26.6f, 46.2f)
            close()
        }
        val rightSideburn = VPath().apply {
            moveTo(74.8f, 33.5f)
            lineTo(70.8f, 33.5f)
            lineTo(71.0f, 48.0f)
            lineTo(73.4f, 46.2f)
            close()
        }
        s.fill(leftSideburn, VPaint.Solid(0xFF2B1C15.toInt()))
        s.fill(rightSideburn, VPaint.Solid(0xFF211510.toInt()))

        // Textured dark-brown hair swept naturally upward & slightly forward with organic feathered crown tufts
        val mainHair = VPath().apply {
            moveTo(25.0f, 36.8f)
            cubicTo(22.4f, 27.5f, 24.4f, 17.8f, 31.8f, 12.6f)
            // First organic upward-swept quiff tuft on upper-left
            cubicTo(35.2f, 9.6f, 39.8f, 7.6f, 44.2f, 7.4f)
            lineTo(42.2f, 9.8f)
            // Main forward-swept high crown volume wave
            cubicTo(48.8f, 5.4f, 58.2f, 4.8f, 65.8f, 8.6f)
            // Natural textured cowlick tuft sweeping slightly forward-right
            lineTo(63.4f, 10.6f)
            cubicTo(68.2f, 10.6f, 72.4f, 13.0f, 74.8f, 16.8f)
            cubicTo(78.6f, 22.6f, 78.2f, 30.2f, 75.0f, 36.8f)
            // Sculpted hairline curving across temples and forehead with natural textured waves
            cubicTo(71.8f, 31.2f, 68.5f, 27.4f, 63.5f, 26.6f)
            cubicTo(58.5f, 25.8f, 55.2f, 28.4f, 50.8f, 28.2f)
            cubicTo(46.2f, 28.0f, 43.2f, 25.2f, 38.2f, 26.0f)
            cubicTo(32.8f, 27.0f, 28.4f, 31.2f, 25.0f, 36.8f)
            close()
        }
        s.fill(
            mainHair,
            VPaint.Linear(
                28f, 8f, 72f, 36f,
                intArrayOf(
                    0xFF4F3426.toInt(),
                    0xFF39241B.toInt(),
                    0xFF271812.toInt(),
                    0xFF1D120D.toInt()
                ),
                floatArrayOf(0f, 0.34f, 0.72f, 1f)
            )
        )

        // Layered sunlit chestnut hair texture locks & swept crown highlights
        s.save()
        s.clipPath(mainHair)
        val lock1 = VPath().apply {
            moveTo(31.5f, 23.5f)
            cubicTo(37.5f, 14.2f, 48.0f, 10.6f, 60.5f, 13.0f)
            cubicTo(52.0f, 14.2f, 42.5f, 17.8f, 36.2f, 24.8f)
            close()
        }
        val lock2 = VPath().apply {
            moveTo(45.0f, 23.8f)
            cubicTo(52.5f, 17.8f, 62.5f, 16.5f, 71.0f, 21.2f)
            cubicTo(63.2f, 20.6f, 54.5f, 22.0f, 48.8f, 26.0f)
            close()
        }
        s.fill(lock1, VPaint.Solid(Argb.withAlpha(0xFF77513E.toInt(), 0.56f)))
        s.fill(lock2, VPaint.Solid(Argb.withAlpha(0xFF6B4736.toInt(), 0.44f)))

        // Fine dark wave separation grooves for crisp editorial texture
        val groove1 = VPath().apply {
            moveTo(37.0f, 24.5f)
            quadTo(48.0f, 16.2f, 63.0f, 17.5f)
        }
        val groove2 = VPath().apply {
            moveTo(52.0f, 27.5f)
            quadTo(61.5f, 22.5f, 71.5f, 25.5f)
        }
        s.stroke(groove1, 1.15f, VPaint.Solid(Argb.withAlpha(0xFF1A0F0B.toInt(), 0.58f)))
        s.stroke(groove2, 1.05f, VPaint.Solid(Argb.withAlpha(0xFF1A0F0B.toInt(), 0.52f)))
        s.restore()

        s.stroke(mainHair, 1.45f, VPaint.Solid(0xFF180E0A.toInt()))
    }

    private fun drawGlasses(s: RenderSurface) {
        // Modern thin-framed dark acetate glasses (rectangular-softened wayfarer profile)
        val leftLens = VPath.roundRect(29.8f, 38.6f, 47.4f, 50.2f, 3.6f)
        val rightLens = VPath.roundRect(52.6f, 38.6f, 70.2f, 50.2f, 3.6f)

        // Subtle cool-white coated glass lens depth + diagonal specular reflection stripes
        for (lens in arrayOf(leftLens, rightLens)) {
            s.fill(lens, VPaint.Solid(Argb.withAlpha(0xFFDCEEFF.toInt(), 0.13f)))
            s.save()
            s.clipPath(lens)
            val x0 = lens.minX
            val y0 = lens.minY
            // Primary broad coated-glass reflection bar
            val glare1 = VPath().apply {
                moveTo(x0 + 2.4f, y0 - 1f)
                lineTo(x0 + 6.0f, y0 - 1f)
                lineTo(x0 + 1.8f, y0 + 13f)
                lineTo(x0 - 1.8f, y0 + 13f)
                close()
            }
            // Secondary crisp thin glint stripe
            val glare2 = VPath().apply {
                moveTo(x0 + 7.6f, y0 - 1f)
                lineTo(x0 + 9.2f, y0 - 1f)
                lineTo(x0 + 5.0f, y0 + 13f)
                lineTo(x0 + 3.4f, y0 + 13f)
                close()
            }
            s.fill(glare1, VPaint.Solid(Argb.withAlpha(0xFFFFFFFF.toInt(), 0.30f)))
            s.fill(glare2, VPaint.Solid(Argb.withAlpha(0xFFFFFFFF.toInt(), 0.18f)))
            s.restore()
        }

        // Subtle soft shadow cast by glasses rim onto cheeks
        val frameShadow = Argb.withAlpha(0xFF472518.toInt(), 0.18f)
        s.line(31.5f, 51.2f, 45.8f, 51.2f, 1.2f, frameShadow)
        s.line(54.2f, 51.2f, 68.5f, 51.2f, 1.2f, frameShadow)

        // Sleek dark thin rims + keyhole bridge + temple arms
        val frameColor = 0xFF18191E.toInt()
        val frameBevel = 0xFF464B58.toInt()

        // Temple arms connecting frames to ears
        s.line(26.6f, 42.4f, 30.0f, 41.8f, 1.45f, frameColor)
        s.line(70.0f, 41.8f, 73.4f, 42.4f, 1.45f, frameColor)

        // Keyhole nose bridge
        val bridge = VPath().apply {
            moveTo(47.2f, 42.4f)
            quadTo(50.0f, 40.9f, 52.8f, 42.4f)
        }
        s.stroke(bridge, 1.55f, VPaint.Solid(frameColor))

        // Main crisp modern thin dark acetate rims
        s.stroke(leftLens, 1.55f, VPaint.Solid(frameColor))
        s.stroke(rightLens, 1.55f, VPaint.Solid(frameColor))

        // Subtle studio catchlight along top edge of each rim
        s.line(32.5f, 38.6f, 44.5f, 38.6f, 0.55f, Argb.withAlpha(frameBevel, 0.90f))
        s.line(55.5f, 38.6f, 67.5f, 38.6f, 0.55f, Argb.withAlpha(frameBevel, 0.90f))
    }

    private fun drawMoodAccents(s: RenderSurface, mood: CoachMood) {
        when (mood) {
            CoachMood.EXCITED -> {
                // Crisp sparkling 4-point brilliance accents floating near temples
                drawSparkle(s, 84.5f, 22.5f, 6.2f, 0xFF39EAE0.toInt())
                drawSparkle(s, 16.5f, 25.0f, 4.4f, 0xFFF3DA9B.toInt())
            }
            CoachMood.SHOCKED -> {
                // Sharp expressive editorial shock-burst ticks near upper-right temple
                val tint = 0xFFEF5350.toInt()
                s.line(79.5f, 21.5f, 86.5f, 16.5f, 2.0f, tint)
                s.line(81.5f, 27.0f, 89.2f, 25.5f, 1.85f, tint)
                s.line(75.5f, 17.5f, 78.8f, 11.2f, 1.75f, tint)
            }
            else -> Unit
        }
    }

    private fun drawSparkle(s: RenderSurface, cx: Float, cy: Float, r: Float, argb: Int) {
        val star = VPath().apply {
            moveTo(cx, cy - r)
            cubicTo(cx + r * 0.14f, cy - r * 0.14f, cx + r * 0.14f, cy - r * 0.14f, cx + r, cy)
            cubicTo(cx + r * 0.14f, cy + r * 0.14f, cx + r * 0.14f, cy + r * 0.14f, cx, cy + r)
            cubicTo(cx - r * 0.14f, cy + r * 0.14f, cx - r * 0.14f, cy + r * 0.14f, cx - r, cy)
            cubicTo(cx - r * 0.14f, cy - r * 0.14f, cx - r * 0.14f, cy - r * 0.14f, cx, cy - r)
            close()
        }
        s.fill(star, VPaint.Solid(argb))
    }
}

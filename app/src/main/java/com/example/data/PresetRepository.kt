package com.example.data

import android.content.Context
import com.example.model.VisualizerPreset
import org.json.JSONArray
import org.json.JSONObject

class PresetRepository(context: Context) {

    private val prefs = context.getSharedPreferences("milkdrop_studio_prefs", Context.MODE_PRIVATE)

    val builtInPresets: List<VisualizerPreset> = listOf(
        VisualizerPreset(
            id = "geiss_cosmic",
            name = "Geiss — Cosmic Feedback",
            author = "Ryan Geiss Tribute",
            zoom = 1.022f, rot = 0.008f, warpAmt = 0.018f, warpMode = 0,
            cx = 0.0f, cy = 0.0f, decay = 0.975f, hueShift = 0.003f,
            chroma = 0.005f, kaleido = 0, shaderStyle = 0, glow = 0.55f,
            waveMode = 0, waveScale = 0.34f, waveHue = 0.52f, shapeMode = 1, beatZoom = 0.032f
        ),
        VisualizerPreset(
            id = "rovastar_kaleido",
            name = "Rovastar — Kaleidoscope Hypnosis",
            author = "Mirror Matrix",
            zoom = 1.016f, rot = 0.015f, warpAmt = 0.024f, warpMode = 2,
            cx = 0.0f, cy = 0.0f, decay = 0.972f, hueShift = 0.006f,
            chroma = 0.008f, kaleido = 6, shaderStyle = 2, glow = 0.68f,
            waveMode = 1, waveScale = 0.38f, waveHue = 0.84f, shapeMode = 2, beatZoom = 0.04f
        ),
        VisualizerPreset(
            id = "flexi_vortex",
            name = "Flexi — Chromatic Vortex",
            author = "Fluid Curl",
            zoom = 1.028f, rot = -0.022f, warpAmt = 0.032f, warpMode = 3,
            cx = 0.02f, cy = -0.01f, decay = 0.978f, hueShift = 0.004f,
            chroma = 0.014f, kaleido = 0, shaderStyle = 1, glow = 0.62f,
            waveMode = 2, waveScale = 0.36f, waveHue = 0.12f, shapeMode = 1, beatZoom = 0.045f
        ),
        VisualizerPreset(
            id = "unchained_tunnel",
            name = "Unchained — Cybernetic Tunnel",
            author = "Neon Grid",
            zoom = 1.04f, rot = 0.004f, warpAmt = 0.012f, warpMode = 1,
            cx = 0.0f, cy = 0.0f, decay = 0.968f, hueShift = 0.002f,
            chroma = 0.009f, kaleido = 4, shaderStyle = 3, glow = 0.72f,
            waveMode = 3, waveScale = 0.4f, waveHue = 0.48f, shapeMode = 3, beatZoom = 0.05f
        ),
        VisualizerPreset(
            id = "aderrasi_mercury",
            name = "Aderrasi — Liquid Mercury",
            author = "Chrome Ripple",
            zoom = 0.985f, rot = 0.005f, warpAmt = 0.028f, warpMode = 0,
            cx = 0.0f, cy = 0.0f, decay = 0.982f, hueShift = 0.001f,
            chroma = 0.004f, kaleido = 0, shaderStyle = 4, glow = 0.50f,
            waveMode = 4, waveScale = 0.35f, waveHue = 0.58f, shapeMode = 0, beatZoom = -0.025f
        ),
        VisualizerPreset(
            id = "krash_supernova",
            name = "Krash — Solar Flare Supernova",
            author = "Plasma Core",
            zoom = 1.034f, rot = 0.011f, warpAmt = 0.026f, warpMode = 1,
            cx = 0.0f, cy = 0.0f, decay = 0.969f, hueShift = 0.005f,
            chroma = 0.011f, kaleido = 0, shaderStyle = 5, glow = 0.80f,
            waveMode = 1, waveScale = 0.42f, waveHue = 0.05f, shapeMode = 1, beatZoom = 0.055f
        ),
        VisualizerPreset(
            id = "eos_hyperbolic",
            name = "Eo.S. — Hyperbolic Bloom",
            author = "Prism Fold",
            zoom = 1.012f, rot = -0.013f, warpAmt = 0.036f, warpMode = 5,
            cx = 0.0f, cy = 0.0f, decay = 0.976f, hueShift = 0.007f,
            chroma = 0.010f, kaleido = 8, shaderStyle = 2, glow = 0.65f,
            waveMode = 5, waveScale = 0.34f, waveHue = 0.72f, shapeMode = 2, beatZoom = 0.036f
        ),
        VisualizerPreset(
            id = "zylot_starfield",
            name = "Zylot — Starfield Warp Drive",
            author = "Hyperdrive",
            zoom = 1.055f, rot = 0.003f, warpAmt = 0.009f, warpMode = 1,
            cx = 0.0f, cy = 0.0f, decay = 0.964f, hueShift = 0.002f,
            chroma = 0.015f, kaleido = 0, shaderStyle = 0, glow = 0.75f,
            waveMode = 3, waveScale = 0.44f, waveHue = 0.56f, shapeMode = 3, beatZoom = 0.06f
        ),
        VisualizerPreset(
            id = "martin_synthwave",
            name = "Martin — Synthwave Horizon",
            author = "Retro Laser",
            zoom = 1.018f, rot = 0.0f, warpAmt = 0.015f, warpMode = 4,
            cx = 0.0f, cy = 0.14f, decay = 0.970f, hueShift = 0.002f,
            chroma = 0.008f, kaleido = 2, shaderStyle = 3, glow = 0.70f,
            waveMode = 0, waveScale = 0.38f, waveHue = 0.88f, shapeMode = 1, beatZoom = 0.03f
        ),
        VisualizerPreset(
            id = "phat_mandala",
            name = "Phat — Acid Mandala",
            author = "Psychedelic Symmetry",
            zoom = 1.014f, rot = 0.025f, warpAmt = 0.030f, warpMode = 2,
            cx = 0.0f, cy = 0.0f, decay = 0.979f, hueShift = 0.011f,
            chroma = 0.012f, kaleido = 10, shaderStyle = 1, glow = 0.68f,
            waveMode = 2, waveScale = 0.36f, waveHue = 0.30f, shapeMode = 2, beatZoom = 0.042f
        ),
        VisualizerPreset(
            id = "yin_abyssal",
            name = "yin — Bioluminescent Deep",
            author = "Abyssal Glow",
            zoom = 1.008f, rot = -0.007f, warpAmt = 0.025f, warpMode = 0,
            cx = -0.02f, cy = 0.02f, decay = 0.985f, hueShift = 0.0025f,
            chroma = 0.004f, kaleido = 0, shaderStyle = 0, glow = 0.72f,
            waveMode = 4, waveScale = 0.33f, waveHue = 0.45f, shapeMode = 1, beatZoom = 0.022f
        ),
        VisualizerPreset(
            id = "bdrv_lattice",
            name = "BDRV — Quantum Lattice",
            author = "Geometric Pulse",
            zoom = 0.992f, rot = 0.018f, warpAmt = 0.022f, warpMode = 4,
            cx = 0.0f, cy = 0.0f, decay = 0.974f, hueShift = 0.0045f,
            chroma = 0.009f, kaleido = 6, shaderStyle = 3, glow = 0.64f,
            waveMode = 5, waveScale = 0.37f, waveHue = 0.62f, shapeMode = 3, beatZoom = 0.038f
        ),
        VisualizerPreset(
            id = "illusion_helix",
            name = "Illusion — Velvet Spiral",
            author = "Double Helix",
            zoom = 1.024f, rot = -0.030f, warpAmt = 0.020f, warpMode = 3,
            cx = 0.0f, cy = 0.0f, decay = 0.977f, hueShift = 0.005f,
            chroma = 0.007f, kaleido = 3, shaderStyle = 5, glow = 0.66f,
            waveMode = 2, waveScale = 0.40f, waveHue = 0.94f, shapeMode = 0, beatZoom = 0.035f
        ),
        VisualizerPreset(
            id = "telek_lissajous",
            name = "Telek — Electric Lissajous",
            author = "Oscilloscope Art",
            zoom = 1.010f, rot = 0.006f, warpAmt = 0.011f, warpMode = 5,
            cx = 0.0f, cy = 0.0f, decay = 0.981f, hueShift = 0.003f,
            chroma = 0.006f, kaleido = 0, shaderStyle = 4, glow = 0.74f,
            waveMode = 4, waveScale = 0.45f, waveHue = 0.35f, shapeMode = 1, beatZoom = 0.028f
        ),
        VisualizerPreset(
            id = "fvese_cathedral",
            name = "Fvese — Emerald Cathedral",
            author = "Gothic Rays",
            zoom = 1.029f, rot = 0.002f, warpAmt = 0.019f, warpMode = 2,
            cx = 0.0f, cy = -0.08f, decay = 0.973f, hueShift = 0.002f,
            chroma = 0.006f, kaleido = 4, shaderStyle = 2, glow = 0.60f,
            waveMode = 1, waveScale = 0.35f, waveHue = 0.38f, shapeMode = 2, beatZoom = 0.04f
        ),
        VisualizerPreset(
            id = "stahlregen_prism",
            name = "Stahlregen — Sub-Zero Prism",
            author = "Crystal Shard",
            zoom = 1.020f, rot = -0.016f, warpAmt = 0.027f, warpMode = 5,
            cx = 0.0f, cy = 0.0f, decay = 0.971f, hueShift = 0.004f,
            chroma = 0.013f, kaleido = 12, shaderStyle = 4, glow = 0.70f,
            waveMode = 3, waveScale = 0.38f, waveHue = 0.54f, shapeMode = 3, beatZoom = 0.045f
        ),
        VisualizerPreset(
            id = "goody_lava",
            name = "Goody — Psychedelic Lava",
            author = "Magma Flow",
            zoom = 1.006f, rot = 0.010f, warpAmt = 0.042f, warpMode = 0,
            cx = 0.0f, cy = 0.0f, decay = 0.980f, hueShift = 0.008f,
            chroma = 0.009f, kaleido = 0, shaderStyle = 5, glow = 0.76f,
            waveMode = 0, waveScale = 0.40f, waveHue = 0.03f, shapeMode = 1, beatZoom = 0.03f
        ),
        VisualizerPreset(
            id = "cope_horizon",
            name = "Cope — Infinite Horizon",
            author = "Dreamscape",
            zoom = 1.017f, rot = 0.004f, warpAmt = 0.021f, warpMode = 3,
            cx = 0.0f, cy = 0.0f, decay = 0.984f, hueShift = 0.0035f,
            chroma = 0.005f, kaleido = 2, shaderStyle = 1, glow = 0.62f,
            waveMode = 1, waveScale = 0.32f, waveHue = 0.67f, shapeMode = 2, beatZoom = 0.026f
        )
    )

    fun getAllPresets(): List<VisualizerPreset> = builtInPresets + loadCustomPresets()

    fun loadCustomPresets(): List<VisualizerPreset> {
        val raw = prefs.getString(KEY_CUSTOM_PRESETS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        VisualizerPreset(
                            id = o.optString("id", "custom_$i"),
                            name = o.getString("name"),
                            author = o.optString("author", "User Custom"),
                            zoom = o.getDouble("zoom").toFloat(),
                            rot = o.getDouble("rot").toFloat(),
                            warpAmt = o.getDouble("warpAmt").toFloat(),
                            warpMode = o.getInt("warpMode"),
                            cx = o.optDouble("cx", 0.0).toFloat(),
                            cy = o.optDouble("cy", 0.0).toFloat(),
                            decay = o.getDouble("decay").toFloat(),
                            hueShift = o.getDouble("hueShift").toFloat(),
                            chroma = o.getDouble("chroma").toFloat(),
                            kaleido = o.getInt("kaleido"),
                            shaderStyle = o.optInt("shaderStyle", 0),
                            glow = o.getDouble("glow").toFloat(),
                            waveMode = o.getInt("waveMode"),
                            waveScale = o.getDouble("waveScale").toFloat(),
                            waveHue = o.getDouble("waveHue").toFloat(),
                            shapeMode = o.optInt("shapeMode", 1),
                            beatZoom = o.getDouble("beatZoom").toFloat(),
                            isCustom = true
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveCustomPreset(preset: VisualizerPreset): List<VisualizerPreset> {
        val existing = loadCustomPresets().toMutableList()
        val entry = preset.copy(
            id = "custom_${System.currentTimeMillis()}",
            author = "User Custom",
            isCustom = true
        )
        existing.add(entry)
        persistCustomPresets(existing)
        return builtInPresets + existing
    }

    fun deleteCustomPreset(id: String): List<VisualizerPreset> {
        val updated = loadCustomPresets().filterNot { it.id == id }
        persistCustomPresets(updated)
        return builtInPresets + updated
    }

    private fun persistCustomPresets(list: List<VisualizerPreset>) {
        val arr = JSONArray()
        for (p in list) {
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("author", p.author)
                    put("zoom", p.zoom.toDouble())
                    put("rot", p.rot.toDouble())
                    put("warpAmt", p.warpAmt.toDouble())
                    put("warpMode", p.warpMode)
                    put("cx", p.cx.toDouble())
                    put("cy", p.cy.toDouble())
                    put("decay", p.decay.toDouble())
                    put("hueShift", p.hueShift.toDouble())
                    put("chroma", p.chroma.toDouble())
                    put("kaleido", p.kaleido)
                    put("shaderStyle", p.shaderStyle)
                    put("glow", p.glow.toDouble())
                    put("waveMode", p.waveMode)
                    put("waveScale", p.waveScale.toDouble())
                    put("waveHue", p.waveHue.toDouble())
                    put("shapeMode", p.shapeMode)
                    put("beatZoom", p.beatZoom.toDouble())
                }
            )
        }
        prefs.edit().putString(KEY_CUSTOM_PRESETS, arr.toString()).apply()
    }

    companion object {
        private const val KEY_CUSTOM_PRESETS = "custom_presets_json"
    }
}

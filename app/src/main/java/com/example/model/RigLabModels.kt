package com.example.model

import org.json.JSONArray
import org.json.JSONObject

enum class StudioTab(val label: String) {
    INSPECTOR("Inspector"),
    MAPPING("Mapeo"),
    ANIMATE("Animar"),
    EXPORT("Exportar"),
    CONSOLE("Consola"),
}

enum class RigSlot(val key: String, val displayLabel: String) {
    ROOT("root", "root / hips"),
    HEAD("head", "head"),
    TORSO("torso", "torso"),
    ARM_L("arm_L", "arm_L"),
    HAND_L("hand_L", "hand_L"),
    ARM_R("arm_R", "arm_R"),
    HAND_R("hand_R", "hand_R"),
    LEG_L("leg_L", "leg_L"),
    LEG_R("leg_R", "leg_R"),
}

enum class ProceduralMode(val id: String, val label: String) {
    IDLE("IDLE", "IDLE"),
    WALK("WALK", "WALK"),
    SPRINT("SPRINT", "SPRINT"),
    SLIDE("SLIDE", "SLIDE"),
    JUMP("JUMP", "JUMP"),
    FALL("FALL", "FALL"),
    LAND("LAND", "LAND"),
    GRAPPLE("GRAPPLE", "GRAPPLE"),
}

enum class LogLevel(val tag: String) {
    INFO("INFO"),
    EVENT("EVENT"),
    WARN("WARN"),
    ERROR("ERROR"),
}

data class SlotMapping(
    val nodeName: String = "",
    val rotX: Float = 0f,
    val rotY: Float = 0f,
    val rotZ: Float = 0f,
    val posX: Float = 0f,
    val posY: Float = 0f,
    val posZ: Float = 0f,
    val signX: Int = 1,
    val signY: Int = 1,
    val signZ: Int = 1,
)

data class BoneInfo(
    val name: String,
    val parent: String,
    val index: Int,
)

data class NodeInfo(
    val name: String,
    val type: String,
    val depth: Int,
    val isBone: Boolean,
    val isMesh: Boolean,
    val isSkinned: Boolean,
    val parent: String,
)

data class ClipInfo(
    val name: String,
    val duration: Float,
    val tracks: Int,
)

data class BoundingBoxInfo(
    val min: List<Float>,
    val max: List<Float>,
    val size: List<Float>,
    val center: List<Float>,
)

data class ModelInspector(
    val modelName: String = "",
    val hasSkins: Boolean = false,
    val skinCount: Int = 0,
    val boneCount: Int = 0,
    val meshCount: Int = 0,
    val triangles: Int = 0,
    val vertices: Int = 0,
    val materialCount: Int = 0,
    val materials: List<String> = emptyList(),
    val animationCount: Int = 0,
    val animations: List<ClipInfo> = emptyList(),
    val bones: List<BoneInfo> = emptyList(),
    val nodes: List<NodeInfo> = emptyList(),
    val boundingBox: BoundingBoxInfo? = null,
)

data class ConsoleLog(
    val id: Long,
    val level: LogLevel,
    val tag: String,
    val message: String,
    val timestampMs: Long,
)

data class ExportPayload(
    val filename: String,
    val mimeType: String,
    val textContent: String? = null,
    val binaryBase64: String? = null,
    val warningMessage: String? = null,
)

data class RigLabUiState(
    val engineReady: Boolean = false,
    val isLoadingFile: Boolean = false,
    val selectedTab: StudioTab = StudioTab.INSPECTOR,
    val panelExpanded: Boolean = true,
    val inspector: ModelInspector = ModelInspector(),
    val mapping: Map<RigSlot, SlotMapping> = RigSlot.entries.associateWith { SlotMapping() },
    val expandedSlot: RigSlot? = RigSlot.ROOT,
    val fallbackMode: String = "pivots", // "pivots" | "virtual_skeleton"
    val selectedNodeName: String = "",
    val sourceMode: String = "procedural", // "procedural" | "clip"
    val proceduralMode: ProceduralMode = ProceduralMode.IDLE,
    val selectedClipName: String = "",
    val playing: Boolean = true,
    val speed: Float = 1.0f,
    val amplitude: Float = 1.0f,
    val lean: Float = 0.0f,
    val grappleX: Float = -1.35f,
    val grappleY: Float = 2.15f,
    val grappleZ: Float = 0.85f,
    val showSkeleton: Boolean = true,
    val showBBox: Boolean = false,
    val showWireframe: Boolean = false,
    val showGrid: Boolean = true,
    val showAxes: Boolean = true,
    val logs: List<ConsoleLog> = emptyList(),
    val logFilter: LogLevel? = null,
    val statusBanner: String? = null,
    val lastExportJsonPreview: String = "",
    val pendingExport: ExportPayload? = null,
) {
    val availableNodeNames: List<String>
        get() = if (fallbackMode == "virtual_skeleton" && !inspector.hasSkins) {
            listOf(
                "vRig_Hips", "vRig_Torso", "vRig_Head",
                "vRig_Arm_L", "vRig_Hand_L",
                "vRig_Arm_R", "vRig_Hand_R",
                "vRig_Leg_L", "vRig_Leg_R",
            )
        } else {
            inspector.nodes.map { it.name }.filter { it.isNotBlank() }
        }
}

fun mappingToJsonString(mapping: Map<RigSlot, SlotMapping>): String {
    val root = JSONObject()
    RigSlot.entries.forEach { slot ->
        val m = mapping[slot] ?: SlotMapping()
        val obj = JSONObject()
        obj.put("nodeName", m.nodeName)
        obj.put("rotOffset", JSONArray().put(m.rotX.toDouble()).put(m.rotY.toDouble()).put(m.rotZ.toDouble()))
        obj.put("posOffset", JSONArray().put(m.posX.toDouble()).put(m.posY.toDouble()).put(m.posZ.toDouble()))
        obj.put("axisSign", JSONArray().put(m.signX).put(m.signY).put(m.signZ))
        root.put(slot.key, obj)
    }
    return root.toString()
}

fun parseInspectionPayload(rawJson: String): Pair<ModelInspector, Map<RigSlot, SlotMapping>> {
    val root = JSONObject(rawJson)
    val insp = root.getJSONObject("inspector")

    val bonesArr = insp.optJSONArray("bones") ?: JSONArray()
    val bones = List(bonesArr.length()) { i ->
        val b = bonesArr.getJSONObject(i)
        BoneInfo(b.optString("name"), b.optString("parent"), b.optInt("index", i))
    }

    val nodesArr = insp.optJSONArray("nodes") ?: JSONArray()
    val nodes = List(nodesArr.length()) { i ->
        val n = nodesArr.getJSONObject(i)
        NodeInfo(
            name = n.optString("name"),
            type = n.optString("type"),
            depth = n.optInt("depth"),
            isBone = n.optBoolean("isBone"),
            isMesh = n.optBoolean("isMesh"),
            isSkinned = n.optBoolean("isSkinned"),
            parent = n.optString("parent"),
        )
    }

    val animArr = insp.optJSONArray("animations") ?: JSONArray()
    val clips = List(animArr.length()) { i ->
        val a = animArr.getJSONObject(i)
        ClipInfo(a.optString("name"), a.optDouble("duration", 0.0).toFloat(), a.optInt("tracks"))
    }

    val matsArr = insp.optJSONArray("materials") ?: JSONArray()
    val mats = List(matsArr.length()) { i -> matsArr.optString(i) }

    val bbObj = insp.optJSONObject("boundingBox")
    val bbox = bbObj?.let {
        BoundingBoxInfo(
            min = it.optJSONArray("min").toFloatList(),
            max = it.optJSONArray("max").toFloatList(),
            size = it.optJSONArray("size").toFloatList(),
            center = it.optJSONArray("center").toFloatList(),
        )
    }

    val inspector = ModelInspector(
        modelName = insp.optString("modelName"),
        hasSkins = insp.optBoolean("hasSkins"),
        skinCount = insp.optInt("skinCount"),
        boneCount = insp.optInt("boneCount"),
        meshCount = insp.optInt("meshCount"),
        triangles = insp.optInt("triangles"),
        vertices = insp.optInt("vertices"),
        materialCount = insp.optInt("materialCount"),
        materials = mats,
        animationCount = insp.optInt("animationCount"),
        animations = clips,
        bones = bones,
        nodes = nodes,
        boundingBox = bbox,
    )

    val mapObj = root.optJSONObject("mapping") ?: JSONObject()
    val parsedMap = RigSlot.entries.associateWith { slot ->
        val sObj = mapObj.optJSONObject(slot.key) ?: return@associateWith SlotMapping()
        val rOff = sObj.optJSONArray("rotOffset").toFloatList()
        val pOff = sObj.optJSONArray("posOffset").toFloatList()
        val sign = sObj.optJSONArray("axisSign")
        SlotMapping(
            nodeName = sObj.optString("nodeName"),
            rotX = rOff.getOrElse(0) { 0f },
            rotY = rOff.getOrElse(1) { 0f },
            rotZ = rOff.getOrElse(2) { 0f },
            posX = pOff.getOrElse(0) { 0f },
            posY = pOff.getOrElse(1) { 0f },
            posZ = pOff.getOrElse(2) { 0f },
            signX = sign?.optInt(0, 1) ?: 1,
            signY = sign?.optInt(1, 1) ?: 1,
            signZ = sign?.optInt(2, 1) ?: 1,
        )
    }

    return inspector to parsedMap
}

private fun JSONArray?.toFloatList(): List<Float> {
    if (this == null) return emptyList()
    return List(length()) { i -> optDouble(i, 0.0).toFloat() }
}

package com.example.viewmodel

import androidx.lifecycle.ViewModel
import com.example.model.ConsoleLog
import com.example.model.ExportPayload
import com.example.model.LogLevel
import com.example.model.ProceduralMode
import com.example.model.RigLabUiState
import com.example.model.RigSlot
import com.example.model.SlotMapping
import com.example.model.StudioTab
import com.example.model.mappingToJsonString
import com.example.model.parseInspectionPayload
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject

class RigLabViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(RigLabUiState())
    val uiState: StateFlow<RigLabUiState> = _uiState.asStateFlow()

    // Emits JavaScript commands to execute inside the Three.js WebView
    private val _jsCommands = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val jsCommands: SharedFlow<String> = _jsCommands.asSharedFlow()

    private var nextLogId = 1L

    private fun eval(js: String) {
        _jsCommands.tryEmit(js)
    }

    // ---- Callbacks from Three.js WebView Bridge ----

    fun onEngineReady() {
        _uiState.update { it.copy(engineReady = true) }
    }

    fun onModelInspected(rawJson: String) {
        runCatching { parseInspectionPayload(rawJson) }
            .onSuccess { (inspector, mapping) ->
                _uiState.update { current ->
                    val defaultClip = inspector.animations.firstOrNull()?.name ?: ""
                    val nextSource = if (current.sourceMode == "clip" && inspector.animations.isEmpty()) "procedural" else current.sourceMode
                    current.copy(
                        isLoadingFile = false,
                        inspector = inspector,
                        mapping = mapping,
                        selectedClipName = defaultClip,
                        sourceMode = nextSource,
                        selectedNodeName = "",
                        statusBanner = if (!inspector.hasSkins) {
                            "Sin skin/huesos detectados — activa Modo Pivotes o Esqueleto Virtual."
                        } else null,
                    )
                }
            }
            .onFailure { err ->
                appendLog(LogLevel.ERROR, "BRIDGE", "Error leyendo inspección: ${err.message}", System.currentTimeMillis())
                _uiState.update { it.copy(isLoadingFile = false) }
            }
    }

    fun onLog(levelRaw: String, tag: String, message: String, timestampMs: Long) {
        val level = when (levelRaw.uppercase()) {
            "EVENT" -> LogLevel.EVENT
            "WARN" -> LogLevel.WARN
            "ERROR" -> LogLevel.ERROR
            else -> LogLevel.INFO
        }
        appendLog(level, tag, message, timestampMs)
    }

    fun appendLog(level: LogLevel, tag: String, message: String, timestampMs: Long = System.currentTimeMillis()) {
        val entry = ConsoleLog(nextLogId++, level, tag, message, timestampMs)
        _uiState.update { st ->
            val updated = (listOf(entry) + st.logs).take(220)
            st.copy(logs = updated)
        }
    }

    fun onGrappleTargetChangedFrom3D(x: Float, y: Float, z: Float) {
        _uiState.update { it.copy(grappleX = x, grappleY = y, grappleZ = z) }
    }

    fun onLoadError(message: String) {
        _uiState.update { it.copy(isLoadingFile = false, statusBanner = "Error cargando GLB: $message") }
    }

    fun onExportJsonReady(filename: String, json: String) {
        _uiState.update {
            it.copy(
                lastExportJsonPreview = json,
                pendingExport = ExportPayload(
                    filename = filename,
                    mimeType = "application/json",
                    textContent = json,
                ),
            )
        }
    }

    fun onExportGlbReady(filename: String, base64: String, hadSkin: Boolean, warning: String) {
        _uiState.update {
            it.copy(
                pendingExport = ExportPayload(
                    filename = filename,
                    mimeType = "model/gltf-binary",
                    binaryBase64 = base64,
                    warningMessage = warning.ifBlank { null },
                ),
                statusBanner = if (!hadSkin && warning.isNotBlank()) warning else "GLB listo para guardar: $filename",
            )
        }
    }

    fun consumePendingExport() {
        _uiState.update { it.copy(pendingExport = null) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    // ---- User Actions ----

    fun selectTab(tab: StudioTab) {
        _uiState.update { it.copy(selectedTab = tab, panelExpanded = true) }
    }

    fun togglePanelExpanded() {
        _uiState.update { it.copy(panelExpanded = !it.panelExpanded) }
    }

    fun loadDemoModel(demoId: String) {
        _uiState.update { it.copy(isLoadingFile = true, fallbackMode = "pivots") }
        eval("window.RigLab && window.RigLab.loadDemo(${JSONObject.quote(demoId)});")
    }

    fun loadGlbBase64(filename: String, base64: String) {
        _uiState.update { it.copy(isLoadingFile = true, fallbackMode = "pivots") }
        eval("window.RigLab && window.RigLab.loadGlbBase64(${JSONObject.quote(filename)}, ${JSONObject.quote(base64)});")
    }

    fun setFallbackMode(mode: String) {
        _uiState.update { it.copy(fallbackMode = mode) }
        eval("window.RigLab && window.RigLab.setFallbackMode(${JSONObject.quote(mode)});")
    }

    fun selectNode(name: String) {
        val next = if (_uiState.value.selectedNodeName == name) "" else name
        _uiState.update { it.copy(selectedNodeName = next) }
        eval("window.RigLab && window.RigLab.selectNode(${JSONObject.quote(next)});")
    }

    fun toggleExpandedSlot(slot: RigSlot) {
        _uiState.update { it.copy(expandedSlot = if (it.expandedSlot == slot) null else slot) }
    }

    fun updateSlotMapping(slot: RigSlot, transform: (SlotMapping) -> SlotMapping) {
        var newMap: Map<RigSlot, SlotMapping> = emptyMap()
        _uiState.update { st ->
            val updated = st.mapping.toMutableMap()
            val cur = updated[slot] ?: SlotMapping()
            updated[slot] = transform(cur)
            newMap = updated
            st.copy(mapping = updated)
        }
        val json = mappingToJsonString(newMap)
        eval("window.RigLab && window.RigLab.setMapping(${JSONObject.quote(json)});")
    }

    fun autoSuggestMapping() {
        eval("window.RigLab && window.RigLab.autoSuggestMapping();")
    }

    fun clearAllMappings() {
        val empty = RigSlot.entries.associateWith { SlotMapping() }
        _uiState.update { it.copy(mapping = empty) }
        eval("window.RigLab && window.RigLab.setMapping(${JSONObject.quote(mappingToJsonString(empty))});")
        appendLog(LogLevel.INFO, "RIG", "Todos los slots del mapeo fueron limpiados.")
    }

    fun setProceduralMode(mode: ProceduralMode) {
        _uiState.update { it.copy(sourceMode = "procedural", proceduralMode = mode) }
        eval("window.RigLab && window.RigLab.setAnimationMode(${JSONObject.quote(mode.id)});")
    }

    fun setSourceMode(source: String) {
        _uiState.update { it.copy(sourceMode = source) }
        eval("window.RigLab && window.RigLab.setSourceMode(${JSONObject.quote(source)});")
    }

    fun playClip(clipName: String) {
        _uiState.update { it.copy(sourceMode = "clip", selectedClipName = clipName) }
        eval("window.RigLab && window.RigLab.playClip(${JSONObject.quote(clipName)});")
    }

    fun updateAnimParams(speed: Float? = null, amplitude: Float? = null, lean: Float? = null) {
        var s = 1f; var a = 1f; var l = 0f
        _uiState.update { st ->
            s = speed ?: st.speed
            a = amplitude ?: st.amplitude
            l = lean ?: st.lean
            st.copy(speed = s, amplitude = a, lean = l)
        }
        eval("window.RigLab && window.RigLab.setAnimParams($s, $a, $l);")
    }

    fun togglePlayPause() {
        val next = !_uiState.value.playing
        _uiState.update { it.copy(playing = next) }
        eval("window.RigLab && window.RigLab.setPlaying($next);")
    }

    fun resetPose() {
        eval("window.RigLab && window.RigLab.resetPose();")
    }

    fun resetCamera() {
        eval("window.RigLab && window.RigLab.resetCamera();")
    }

    fun updateGrappleTarget(x: Float? = null, y: Float? = null, z: Float? = null) {
        var gx = 0f; var gy = 0f; var gz = 0f
        _uiState.update { st ->
            gx = x ?: st.grappleX
            gy = y ?: st.grappleY
            gz = z ?: st.grappleZ
            st.copy(grappleX = gx, grappleY = gy, grappleZ = gz)
        }
        eval("window.RigLab && window.RigLab.setGrappleTarget($gx, $gy, $gz);")
    }

    fun toggleOverlay(key: String) {
        var enabled = false
        _uiState.update { st ->
            when (key) {
                "skeleton" -> { enabled = !st.showSkeleton; st.copy(showSkeleton = enabled) }
                "bbox" -> { enabled = !st.showBBox; st.copy(showBBox = enabled) }
                "wireframe" -> { enabled = !st.showWireframe; st.copy(showWireframe = enabled) }
                "grid" -> { enabled = !st.showGrid; st.copy(showGrid = enabled) }
                "axes" -> { enabled = !st.showAxes; st.copy(showAxes = enabled) }
                else -> st
            }
        }
        eval("window.RigLab && window.RigLab.setOverlay(${JSONObject.quote(key)}, $enabled);")
    }

    fun setLogFilter(level: LogLevel?) {
        _uiState.update { it.copy(logFilter = level) }
    }

    fun clearLogs() {
        _uiState.update { it.copy(logs = emptyList()) }
    }

    fun requestExportJson() {
        eval("window.RigLab && window.RigLab.exportJson();")
    }

    fun requestExportGlb() {
        eval("window.RigLab && window.RigLab.exportGlb();")
    }
}

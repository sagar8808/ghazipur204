package com.example.ui

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PreferencesRepository
import com.example.engine.ExportManager
import com.example.engine.ImageProcessor
import com.example.model.BulkImageItem
import com.example.model.BulkItemStatus
import com.example.model.CompressionPreset
import com.example.model.CropAspectRatio
import com.example.model.CropTransformState
import com.example.model.EditConfig
import com.example.model.EditorSubTab
import com.example.model.ImageFormat
import com.example.model.LoadedImage
import com.example.model.ProcessedResult
import com.example.model.QuickToolSpec
import com.example.model.RecentImageEntry
import com.example.model.ResizePreset
import com.example.model.ResizeUnit
import com.example.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

enum class AppDestination(val label: String) {
    DASHBOARD("Studio"),
    EDITOR("Editor"),
    BULK("Bulk"),
    TOOLS("Tools")
}

enum class BulkResizeMode(val label: String) {
    EXACT_DIMENSIONS("Exact Size"),
    MAX_WIDTH("Fit Width"),
    PERCENTAGE("Scale %")
}

data class BulkConfigState(
    val mode: BulkResizeMode = BulkResizeMode.MAX_WIDTH,
    val widthPx: Int = 1280,
    val heightPx: Int = 720,
    val scalePercent: Int = 75,
    val outputFormat: ImageFormat = ImageFormat.JPEG,
    val quality: Int = 82
)

data class PixelResizerUiState(
    val currentDestination: AppDestination = AppDestination.DASHBOARD,
    val editorSubTab: EditorSubTab = EditorSubTab.RESIZE,
    val isLoadingImage: Boolean = false,
    val isProcessingPreview: Boolean = false,
    val loadedImage: LoadedImage? = null,
    val editConfig: EditConfig = EditConfig(targetWidth = 1080, targetHeight = 1080),
    val processedResult: ProcessedResult? = null,
    val selectedPresetId: String = "custom",
    val activeQuickToolTitle: String? = null,
    val recentImages: List<RecentImageEntry> = emptyList(),
    val bulkItems: List<BulkImageItem> = emptyList(),
    val bulkConfig: BulkConfigState = BulkConfigState(),
    val isBulkProcessing: Boolean = false,
    val bulkProgress: Float = 0f,
    val errorMessage: String? = null
)

sealed class UiEvent {
    data class ShowMessage(val message: String) : UiEvent()
    data class RequestSaveSingleDocument(val suggestedFileName: String, val mimeType: String, val bytes: ByteArray) : UiEvent()
    data class RequestSaveZipDocument(val suggestedFileName: String, val bytes: ByteArray) : UiEvent()
}

class PixelResizerViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PreferencesRepository(application.applicationContext)

    val themeMode: StateFlow<ThemeMode> = prefs.themeMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ThemeMode.SYSTEM
    )

    private val _uiState = MutableStateFlow(PixelResizerUiState())
    val uiState: StateFlow<PixelResizerUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>()
    val events = _events.asSharedFlow()

    private var previewJob: Job? = null
    private var bulkJob: Job? = null
    private var pendingQuickTool: QuickToolSpec? = null

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            prefs.setThemeMode(mode)
        }
    }

    fun navigateTo(destination: AppDestination) {
        _uiState.update { it.copy(currentDestination = destination, errorMessage = null) }
    }

    fun selectEditorSubTab(tab: EditorSubTab) {
        _uiState.update { it.copy(editorSubTab = tab) }
    }

    fun setPendingQuickTool(tool: QuickToolSpec?) {
        pendingQuickTool = tool
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun loadSingleImage(uri: Uri, applyTool: QuickToolSpec? = pendingQuickTool) {
        pendingQuickTool = null
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingImage = true, errorMessage = null) }
            val result = withContext(Dispatchers.IO) {
                ImageProcessor.decodeImageFromUri(getApplication(), uri)
            }
            result.onSuccess { loaded ->
                val defaultBaseName = "${ImageProcessor.stripExtension(loaded.fileName)}_resized"
                val baseConfig = EditConfig(
                    targetWidth = loaded.originalWidth,
                    targetHeight = loaded.originalHeight,
                    lockAspectRatio = true,
                    unit = ResizeUnit.PIXELS,
                    dpi = 300,
                    quality = 88,
                    outputFormat = loaded.sourceFormat,
                    customFileName = defaultBaseName,
                    cropTransform = CropTransformState()
                )

                val configured = if (applyTool != null) {
                    applyQuickToolToConfig(loaded, baseConfig, applyTool)
                } else {
                    baseConfig
                }

                val recent = RecentImageEntry(
                    id = loaded.id,
                    uri = loaded.uri,
                    fileName = loaded.fileName,
                    width = loaded.originalWidth,
                    height = loaded.originalHeight,
                    sizeBytes = loaded.originalSizeBytes,
                    format = loaded.sourceFormat,
                    lastAction = applyTool?.title ?: "Opened in Editor"
                )

                _uiState.update { state ->
                    val updatedRecents = (listOf(recent) + state.recentImages.filterNot { it.uri == uri }).take(8)
                    state.copy(
                        isLoadingImage = false,
                        currentDestination = AppDestination.EDITOR,
                        editorSubTab = applyTool?.initialSubTab ?: state.editorSubTab,
                        loadedImage = loaded,
                        editConfig = configured,
                        selectedPresetId = if (applyTool != null) "custom" else "original",
                        activeQuickToolTitle = applyTool?.title,
                        recentImages = updatedRecents
                    )
                }
                triggerLiveProcessing(immediate = true)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingImage = false,
                        errorMessage = err.message ?: "Unable to open selected image."
                    )
                }
            }
        }
    }

    fun applyQuickToolToCurrentOrRequestPick(tool: QuickToolSpec, onNeedImagePick: () -> Unit) {
        val current = _uiState.value.loadedImage
        if (current == null) {
            pendingQuickTool = tool
            onNeedImagePick()
        } else {
            val updated = applyQuickToolToConfig(current, _uiState.value.editConfig, tool)
            _uiState.update {
                it.copy(
                    currentDestination = AppDestination.EDITOR,
                    editorSubTab = tool.initialSubTab,
                    editConfig = updated,
                    activeQuickToolTitle = tool.title,
                    selectedPresetId = "custom"
                )
            }
            triggerLiveProcessing(immediate = true)
        }
    }

    private fun applyQuickToolToConfig(
        loaded: LoadedImage,
        current: EditConfig,
        tool: QuickToolSpec
    ): EditConfig {
        val aspect = loaded.originalWidth.toFloat() / max(1, loaded.originalHeight).toFloat()
        val w: Int
        val h: Int
        val lock: Boolean
        when {
            tool.targetWidth != null && tool.targetHeight != null -> {
                w = tool.targetWidth
                h = tool.targetHeight
                lock = false
            }
            tool.targetWidth != null -> {
                w = minOf(tool.targetWidth, loaded.originalWidth)
                h = (w / aspect).roundToInt().coerceAtLeast(1)
                lock = true
            }
            else -> {
                w = loaded.originalWidth
                h = loaded.originalHeight
                lock = true
            }
        }
        return current.copy(
            targetWidth = w,
            targetHeight = h,
            lockAspectRatio = lock,
            outputFormat = tool.targetFormat,
            quality = tool.targetQuality,
            customFileName = "${ImageProcessor.stripExtension(loaded.fileName)}_${tool.id.name.lowercase()}"
        )
    }

    fun clearRecentImages() {
        _uiState.update { it.copy(recentImages = emptyList()) }
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage("Recent history cleared."))
        }
    }

    // --- RESIZE CONTROLS ---

    fun updateWidthPx(newWidth: Int) {
        val state = _uiState.value
        val loaded = state.loadedImage ?: return
        val clampedW = newWidth.coerceIn(1, 8192)
        val (srcW, srcH) = ImageProcessor.computeCroppedDimensions(
            loaded.originalWidth,
            loaded.originalHeight,
            state.editConfig.cropTransform
        )
        val newHeight = if (state.editConfig.lockAspectRatio) {
            (clampedW.toFloat() * srcH / max(1, srcW)).roundToInt().coerceIn(1, 8192)
        } else {
            state.editConfig.targetHeight
        }
        _uiState.update {
            it.copy(
                editConfig = it.editConfig.copy(targetWidth = clampedW, targetHeight = newHeight),
                selectedPresetId = "custom",
                activeQuickToolTitle = null
            )
        }
        triggerLiveProcessing()
    }

    fun updateHeightPx(newHeight: Int) {
        val state = _uiState.value
        val loaded = state.loadedImage ?: return
        val clampedH = newHeight.coerceIn(1, 8192)
        val (srcW, srcH) = ImageProcessor.computeCroppedDimensions(
            loaded.originalWidth,
            loaded.originalHeight,
            state.editConfig.cropTransform
        )
        val newWidth = if (state.editConfig.lockAspectRatio) {
            (clampedH.toFloat() * srcW / max(1, srcH)).roundToInt().coerceIn(1, 8192)
        } else {
            state.editConfig.targetWidth
        }
        _uiState.update {
            it.copy(
                editConfig = it.editConfig.copy(targetWidth = newWidth, targetHeight = clampedH),
                selectedPresetId = "custom",
                activeQuickToolTitle = null
            )
        }
        triggerLiveProcessing()
    }

    fun updatePercentage(percent: Int) {
        val state = _uiState.value
        val loaded = state.loadedImage ?: return
        val pct = percent.coerceIn(5, 400)
        val (srcW, srcH) = ImageProcessor.computeCroppedDimensions(
            loaded.originalWidth,
            loaded.originalHeight,
            state.editConfig.cropTransform
        )
        val w = (srcW * pct / 100f).roundToInt().coerceIn(1, 8192)
        val h = (srcH * pct / 100f).roundToInt().coerceIn(1, 8192)
        _uiState.update {
            it.copy(
                editConfig = it.editConfig.copy(targetWidth = w, targetHeight = h),
                selectedPresetId = "custom",
                activeQuickToolTitle = null
            )
        }
        triggerLiveProcessing()
    }

    fun toggleAspectRatioLock() {
        _uiState.update {
            it.copy(editConfig = it.editConfig.copy(lockAspectRatio = !it.editConfig.lockAspectRatio))
        }
    }

    fun setResizeUnit(unit: ResizeUnit) {
        _uiState.update {
            it.copy(editConfig = it.editConfig.copy(unit = unit))
        }
    }

    fun setDpi(dpi: Int) {
        _uiState.update {
            it.copy(editConfig = it.editConfig.copy(dpi = dpi.coerceIn(36, 600)))
        }
    }

    fun applyResizePreset(preset: ResizePreset) {
        if (preset.isCustom) {
            _uiState.update { it.copy(selectedPresetId = preset.id) }
            return
        }
        _uiState.update {
            it.copy(
                selectedPresetId = preset.id,
                activeQuickToolTitle = null,
                editConfig = it.editConfig.copy(
                    targetWidth = preset.widthPx,
                    targetHeight = preset.heightPx,
                    lockAspectRatio = false
                )
            )
        }
        triggerLiveProcessing(immediate = true)
    }

    fun resetOriginalDimensions() {
        val loaded = _uiState.value.loadedImage ?: return
        val (cropW, cropH) = ImageProcessor.computeCroppedDimensions(
            loaded.originalWidth,
            loaded.originalHeight,
            _uiState.value.editConfig.cropTransform
        )
        _uiState.update {
            it.copy(
                selectedPresetId = "original",
                activeQuickToolTitle = null,
                editConfig = it.editConfig.copy(
                    targetWidth = cropW,
                    targetHeight = cropH,
                    lockAspectRatio = true
                )
            )
        }
        triggerLiveProcessing(immediate = true)
    }

    // --- COMPRESSION & FORMAT ---

    fun setQuality(quality: Int) {
        _uiState.update {
            it.copy(editConfig = it.editConfig.copy(quality = quality.coerceIn(10, 100)))
        }
        triggerLiveProcessing()
    }

    fun applyCompressionPreset(preset: CompressionPreset) {
        _uiState.update {
            val currentFmt = it.editConfig.outputFormat
            val nextFmt = if (!currentFmt.supportsQuality) ImageFormat.JPEG else currentFmt
            it.copy(
                editConfig = it.editConfig.copy(
                    quality = preset.quality,
                    outputFormat = nextFmt
                )
            )
        }
        triggerLiveProcessing(immediate = true)
    }

    fun setOutputFormat(format: ImageFormat) {
        _uiState.update {
            it.copy(editConfig = it.editConfig.copy(outputFormat = format))
        }
        triggerLiveProcessing(immediate = true)
    }

    fun setCustomFileName(name: String) {
        _uiState.update {
            it.copy(editConfig = it.editConfig.copy(customFileName = name))
        }
    }

    // --- CROP & ORIENTATION ---

    fun setCropAspectRatio(ratio: CropAspectRatio) {
        val loaded = _uiState.value.loadedImage ?: return
        val currentCrop = _uiState.value.editConfig.cropTransform
        val rot90 = currentCrop.rotationDegrees == 90 || currentCrop.rotationDegrees == 270
        val w = if (rot90) loaded.originalHeight else loaded.originalWidth
        val h = if (rot90) loaded.originalWidth else loaded.originalHeight

        val fitted = ImageProcessor.fitCropRectForAspectRatio(w, h, ratio).copy(
            rotationDegrees = currentCrop.rotationDegrees,
            flipHorizontal = currentCrop.flipHorizontal,
            flipVertical = currentCrop.flipVertical
        )
        updateCropTransform(fitted, immediate = true)
    }

    fun updateCropRect(left: Float, top: Float, right: Float, bottom: Float) {
        val current = _uiState.value.editConfig.cropTransform
        val l = left.coerceIn(0f, 0.9f)
        val t = top.coerceIn(0f, 0.9f)
        val r = right.coerceIn(l + 0.08f, 1f)
        val b = bottom.coerceIn(t + 0.08f, 1f)
        updateCropTransform(
            current.copy(leftFraction = l, topFraction = t, rightFraction = r, bottomFraction = b),
            immediate = false
        )
    }

    fun rotateCrop(deltaDegrees: Int) {
        val loaded = _uiState.value.loadedImage ?: return
        val current = _uiState.value.editConfig.cropTransform
        val nextAngle = ((current.rotationDegrees + deltaDegrees) % 360 + 360) % 360
        val nextCrop = if (current.aspectRatio != CropAspectRatio.FREE) {
            val rot90 = nextAngle == 90 || nextAngle == 270
            val w = if (rot90) loaded.originalHeight else loaded.originalWidth
            val h = if (rot90) loaded.originalWidth else loaded.originalHeight
            ImageProcessor.fitCropRectForAspectRatio(w, h, current.aspectRatio).copy(
                rotationDegrees = nextAngle,
                flipHorizontal = current.flipHorizontal,
                flipVertical = current.flipVertical
            )
        } else {
            current.copy(rotationDegrees = nextAngle)
        }
        updateCropTransform(nextCrop, immediate = true)
    }

    fun toggleFlipHorizontal() {
        val current = _uiState.value.editConfig.cropTransform
        updateCropTransform(current.copy(flipHorizontal = !current.flipHorizontal), immediate = true)
    }

    fun toggleFlipVertical() {
        val current = _uiState.value.editConfig.cropTransform
        updateCropTransform(current.copy(flipVertical = !current.flipVertical), immediate = true)
    }

    fun resetCrop() {
        updateCropTransform(CropTransformState(), immediate = true)
    }

    private fun updateCropTransform(nextCrop: CropTransformState, immediate: Boolean) {
        val loaded = _uiState.value.loadedImage ?: return
        val (cropW, cropH) = ImageProcessor.computeCroppedDimensions(
            loaded.originalWidth,
            loaded.originalHeight,
            nextCrop
        )
        _uiState.update {
            it.copy(
                editConfig = it.editConfig.copy(
                    cropTransform = nextCrop,
                    targetWidth = cropW,
                    targetHeight = cropH
                )
            )
        }
        triggerLiveProcessing(immediate = immediate)
    }

    private fun triggerLiveProcessing(immediate: Boolean = false) {
        val loaded = _uiState.value.loadedImage ?: return
        val config = _uiState.value.editConfig
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            if (!immediate) delay(180)
            _uiState.update { it.copy(isProcessingPreview = true) }
            val result = withContext(Dispatchers.Default) {
                ImageProcessor.processImage(loaded, config)
            }
            result.onSuccess { processed ->
                _uiState.update {
                    it.copy(
                        isProcessingPreview = false,
                        processedResult = processed
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isProcessingPreview = false,
                        errorMessage = err.message ?: "Failed to process image."
                    )
                }
            }
        }
    }

    // --- SINGLE EXPORT ---

    fun downloadProcessedImage(overrideFormat: ImageFormat? = null) {
        val state = _uiState.value
        val loaded = state.loadedImage ?: return
        viewModelScope.launch {
            val exportConfig = if (overrideFormat != null && overrideFormat != state.editConfig.outputFormat) {
                state.editConfig.copy(outputFormat = overrideFormat)
            } else {
                state.editConfig
            }

            val result = if (overrideFormat == null && state.processedResult != null) {
                Result.success(state.processedResult)
            } else {
                withContext(Dispatchers.Default) {
                    ImageProcessor.processImage(loaded, exportConfig)
                }
            }

            result.onSuccess { processed ->
                val fileName = ExportManager.buildOutputFileName(
                    customName = exportConfig.customFileName,
                    originalName = loaded.fileName,
                    format = processed.format
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val saved = withContext(Dispatchers.IO) {
                        ExportManager.saveImageToMediaStore(
                            context = getApplication(),
                            bytes = processed.bytes,
                            fileName = fileName,
                            format = processed.format
                        )
                    }
                    saved.onSuccess {
                        _events.emit(
                            UiEvent.ShowMessage(
                                "Saved $fileName (${ImageProcessor.formatBytes(processed.sizeBytes)}) to Pictures/Pixel Resizer"
                            )
                        )
                    }.onFailure {
                        _events.emit(
                            UiEvent.RequestSaveSingleDocument(
                                suggestedFileName = fileName,
                                mimeType = processed.format.mimeType,
                                bytes = processed.bytes
                            )
                        )
                    }
                } else {
                    _events.emit(
                        UiEvent.RequestSaveSingleDocument(
                            suggestedFileName = fileName,
                            mimeType = processed.format.mimeType,
                            bytes = processed.bytes
                        )
                    )
                }
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.message ?: "Export failed."))
            }
        }
    }

    fun requestSaveAsDocument() {
        val state = _uiState.value
        val loaded = state.loadedImage ?: return
        val processed = state.processedResult ?: return
        viewModelScope.launch {
            val fileName = ExportManager.buildOutputFileName(
                customName = state.editConfig.customFileName,
                originalName = loaded.fileName,
                format = processed.format
            )
            _events.emit(
                UiEvent.RequestSaveSingleDocument(
                    suggestedFileName = fileName,
                    mimeType = processed.format.mimeType,
                    bytes = processed.bytes
                )
            )
        }
    }

    fun writePendingBytesToUri(uri: Uri, bytes: ByteArray, successMessage: String) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                ExportManager.writeBytesToUri(getApplication(), uri, bytes)
            }
            res.onSuccess {
                _events.emit(UiEvent.ShowMessage(successMessage))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.message ?: "Unable to write file."))
            }
        }
    }

    // --- BULK IMAGE PROCESSING ---

    fun addBulkImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val existingUris = _uiState.value.bulkItems.map { it.uri }.toSet()
            val newUris = uris.filterNot { it in existingUris }
            if (newUris.isEmpty()) {
                _events.emit(UiEvent.ShowMessage("Selected images are already in the bulk queue."))
                return@launch
            }
            val decodedItems = withContext(Dispatchers.IO) {
                newUris.map { uri ->
                    val decoded = ImageProcessor.decodeImageFromUri(getApplication(), uri)
                    decoded.fold(
                        onSuccess = { loaded ->
                            loaded.bitmap.recycle()
                            BulkImageItem(
                                id = loaded.id,
                                uri = uri,
                                fileName = loaded.fileName,
                                originalWidth = loaded.originalWidth,
                                originalHeight = loaded.originalHeight,
                                originalSizeBytes = loaded.originalSizeBytes,
                                sourceFormat = loaded.sourceFormat,
                                hasTransparency = loaded.hasTransparency,
                                status = BulkItemStatus.PENDING
                            )
                        },
                        onFailure = { err ->
                            BulkImageItem(
                                id = uri.toString(),
                                uri = uri,
                                fileName = uri.lastPathSegment ?: "Invalid image",
                                originalWidth = 0,
                                originalHeight = 0,
                                originalSizeBytes = 0,
                                sourceFormat = ImageFormat.JPEG,
                                hasTransparency = false,
                                status = BulkItemStatus.FAILED,
                                errorMessage = err.message ?: "Unsupported file"
                            )
                        }
                    )
                }
            }
            _uiState.update {
                it.copy(
                    currentDestination = AppDestination.BULK,
                    bulkItems = it.bulkItems + decodedItems
                )
            }
        }
    }

    fun removeBulkItem(id: String) {
        _uiState.update { state ->
            state.copy(bulkItems = state.bulkItems.filterNot { it.id == id })
        }
    }

    fun clearBulkItems() {
        bulkJob?.cancel()
        _uiState.update {
            it.copy(
                bulkItems = emptyList(),
                isBulkProcessing = false,
                bulkProgress = 0f
            )
        }
    }

    fun updateBulkConfig(transform: (BulkConfigState) -> BulkConfigState) {
        _uiState.update {
            it.copy(bulkConfig = transform(it.bulkConfig))
        }
    }

    fun processBulkQueue() {
        val items = _uiState.value.bulkItems
        if (items.isEmpty() || _uiState.value.isBulkProcessing) return

        bulkJob?.cancel()
        bulkJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBulkProcessing = true,
                    bulkProgress = 0f,
                    bulkItems = it.bulkItems.map { item ->
                        if (item.status == BulkItemStatus.FAILED && item.originalWidth == 0) item
                        else item.copy(status = BulkItemStatus.PENDING, errorMessage = null, result = null)
                    }
                )
            }

            val config = _uiState.value.bulkConfig
            val total = items.size.coerceAtLeast(1)

            items.forEachIndexed { index, item ->
                if (item.originalWidth == 0) {
                    _uiState.update { it.copy(bulkProgress = (index + 1).toFloat() / total) }
                    return@forEachIndexed
                }

                _uiState.update { state ->
                    state.copy(
                        bulkItems = state.bulkItems.map {
                            if (it.id == item.id) it.copy(status = BulkItemStatus.PROCESSING) else it
                        }
                    )
                }

                val outcome = withContext(Dispatchers.Default) {
                    val decoded = ImageProcessor.decodeImageFromUri(getApplication(), item.uri)
                    decoded.fold(
                        onSuccess = { loaded ->
                            val (targetW, targetH) = computeBulkTargetSize(
                                loaded.originalWidth,
                                loaded.originalHeight,
                                config
                            )
                            val editCfg = EditConfig(
                                targetWidth = targetW,
                                targetHeight = targetH,
                                lockAspectRatio = config.mode != BulkResizeMode.EXACT_DIMENSIONS,
                                quality = config.quality,
                                outputFormat = config.outputFormat
                            )
                            val processed = ImageProcessor.processImage(loaded, editCfg)
                            loaded.bitmap.recycle()
                            processed
                        },
                        onFailure = { Result.failure(it) }
                    )
                }

                _uiState.update { state ->
                    val updatedList = state.bulkItems.map { existing ->
                        if (existing.id != item.id) existing
                        else outcome.fold(
                            onSuccess = { res ->
                                existing.copy(
                                    status = BulkItemStatus.DONE,
                                    result = res,
                                    errorMessage = null
                                )
                            },
                            onFailure = { err ->
                                existing.copy(
                                    status = BulkItemStatus.FAILED,
                                    errorMessage = err.message ?: "Processing error"
                                )
                            }
                        )
                    }
                    state.copy(
                        bulkItems = updatedList,
                        bulkProgress = (index + 1).toFloat() / total
                    )
                }
            }

            _uiState.update { it.copy(isBulkProcessing = false) }
            val doneCount = _uiState.value.bulkItems.count { it.status == BulkItemStatus.DONE }
            val failedCount = _uiState.value.bulkItems.count { it.status == BulkItemStatus.FAILED }
            _events.emit(
                UiEvent.ShowMessage("Bulk complete: $doneCount succeeded, $failedCount failed.")
            )
        }
    }

    private fun computeBulkTargetSize(
        origW: Int,
        origH: Int,
        config: BulkConfigState
    ): Pair<Int, Int> {
        val ratio = origW.toFloat() / max(1, origH).toFloat()
        return when (config.mode) {
            BulkResizeMode.EXACT_DIMENSIONS ->
                config.widthPx.coerceIn(1, 8192) to config.heightPx.coerceIn(1, 8192)
            BulkResizeMode.MAX_WIDTH -> {
                val w = config.widthPx.coerceIn(1, 8192)
                val h = (w / ratio).roundToInt().coerceIn(1, 8192)
                w to h
            }
            BulkResizeMode.PERCENTAGE -> {
                val scale = config.scalePercent.coerceIn(5, 400) / 100f
                val w = (origW * scale).roundToInt().coerceIn(1, 8192)
                val h = (origH * scale).roundToInt().coerceIn(1, 8192)
                w to h
            }
        }
    }

    fun downloadSingleBulkItem(item: BulkImageItem) {
        val res = item.result ?: return
        viewModelScope.launch {
            val fileName = ExportManager.buildOutputFileName(
                customName = "${ImageProcessor.stripExtension(item.fileName)}_resized",
                originalName = item.fileName,
                format = res.format
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val saved = withContext(Dispatchers.IO) {
                    ExportManager.saveImageToMediaStore(getApplication(), res.bytes, fileName, res.format)
                }
                saved.onSuccess {
                    _events.emit(UiEvent.ShowMessage("Saved $fileName to Pictures/Pixel Resizer"))
                }.onFailure {
                    _events.emit(UiEvent.RequestSaveSingleDocument(fileName, res.format.mimeType, res.bytes))
                }
            } else {
                _events.emit(UiEvent.RequestSaveSingleDocument(fileName, res.format.mimeType, res.bytes))
            }
        }
    }

    fun downloadAllBulkAsZip() {
        val completed = _uiState.value.bulkItems.filter { it.status == BulkItemStatus.DONE && it.result != null }
        if (completed.isEmpty()) return

        viewModelScope.launch {
            val zipBytes = withContext(Dispatchers.Default) {
                val entries = completed.map { item ->
                    val res = item.result!!
                    val fileName = ExportManager.buildOutputFileName(
                        customName = "${ImageProcessor.stripExtension(item.fileName)}_resized",
                        originalName = item.fileName,
                        format = res.format
                    )
                    fileName to res.bytes
                }
                ExportManager.createZipArchive(entries)
            }

            val zipName = "pixel_resizer_batch_${completed.size}.zip"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val saved = withContext(Dispatchers.IO) {
                    ExportManager.saveZipToMediaStore(getApplication(), zipBytes, zipName)
                }
                saved.onSuccess {
                    _events.emit(
                        UiEvent.ShowMessage(
                            "Saved $zipName (${ImageProcessor.formatBytes(zipBytes.size.toLong())}) to Downloads/Pixel Resizer"
                        )
                    )
                }.onFailure {
                    _events.emit(UiEvent.RequestSaveZipDocument(zipName, zipBytes))
                }
            } else {
                _events.emit(UiEvent.RequestSaveZipDocument(zipName, zipBytes))
            }
        }
    }
}

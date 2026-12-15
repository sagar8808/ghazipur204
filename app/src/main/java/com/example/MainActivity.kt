package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.ThemeMode
import com.example.ui.AppDestination
import com.example.ui.PixelResizerViewModel
import com.example.ui.UiEvent
import com.example.ui.components.BrandHeaderRow
import com.example.ui.screens.BulkScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.PixelResizerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: PixelResizerViewModel = viewModel()
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            PixelResizerTheme(darkTheme = darkTheme) {
                PixelResizerApp(
                    viewModel = viewModel,
                    themeMode = themeMode
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelResizerApp(
    viewModel: PixelResizerViewModel,
    themeMode: ThemeMode
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingSaveBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingSaveSuccessMsg by remember { mutableStateOf("File saved successfully.") }

    val singlePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.loadSingleImage(uri)
            } else {
                viewModel.setPendingQuickTool(null)
            }
        }
    )

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(25),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                viewModel.addBulkImages(uris)
            }
        }
    )

    val createImageDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/*"),
        onResult = { uri ->
            val bytes = pendingSaveBytes
            pendingSaveBytes = null
            if (uri != null && bytes != null) {
                viewModel.writePendingBytesToUri(uri, bytes, pendingSaveSuccessMsg)
            }
        }
    )

    val createZipDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
        onResult = { uri ->
            val bytes = pendingSaveBytes
            pendingSaveBytes = null
            if (uri != null && bytes != null) {
                viewModel.writePendingBytesToUri(uri, bytes, pendingSaveSuccessMsg)
            }
        }
    )

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.RequestSaveSingleDocument -> {
                    pendingSaveBytes = event.bytes
                    pendingSaveSuccessMsg = "Saved ${event.suggestedFileName}"
                    createImageDocumentLauncher.launch(event.suggestedFileName)
                }
                is UiEvent.RequestSaveZipDocument -> {
                    pendingSaveBytes = event.bytes
                    pendingSaveSuccessMsg = "Saved ${event.suggestedFileName}"
                    createZipDocumentLauncher.launch(event.suggestedFileName)
                }
            }
        }
    }

    BackHandler(enabled = uiState.currentDestination != AppDestination.DASHBOARD) {
        viewModel.navigateTo(AppDestination.DASHBOARD)
    }

    val launchSinglePicker = {
        singlePhotoPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val launchMultiPicker = {
        multiPhotoPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = { BrandHeaderRow() },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    actions = {
                        val nextTheme = when (themeMode) {
                            ThemeMode.SYSTEM -> ThemeMode.LIGHT
                            ThemeMode.LIGHT -> ThemeMode.DARK
                            ThemeMode.DARK -> ThemeMode.SYSTEM
                        }
                        val themeIcon = when (themeMode) {
                            ThemeMode.SYSTEM -> Icons.Rounded.SettingsBrightness
                            ThemeMode.LIGHT -> Icons.Rounded.LightMode
                            ThemeMode.DARK -> Icons.Rounded.DarkMode
                        }
                        IconButton(
                            onClick = { viewModel.setThemeMode(nextTheme) },
                            modifier = Modifier.size(48.dp).testTag("topbar_theme_toggle")
                        ) {
                            Icon(
                                imageVector = themeIcon,
                                contentDescription = "Theme: ${themeMode.label}. Tap to switch."
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar {
                        AppDestination.entries.forEach { dest ->
                            val selected = uiState.currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = destinationIcon(dest, selected),
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("nav_tab_${dest.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = uiState.currentDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = destinationIcon(dest, selected),
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("rail_tab_${dest.name.lowercase()}")
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (uiState.isLoadingImage) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    uiState.errorMessage?.let { error ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 840.dp)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = error,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = viewModel::dismissError,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Dismiss error",
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                        Crossfade(
                            targetState = uiState.currentDestination,
                            animationSpec = tween(220),
                            label = "screen_crossfade"
                        ) { destination ->
                            when (destination) {
                                AppDestination.DASHBOARD -> DashboardScreen(
                                    recentImages = uiState.recentImages,
                                    onPickSingleImage = {
                                        viewModel.setPendingQuickTool(null)
                                        launchSinglePicker()
                                    },
                                    onPickMultipleImages = launchMultiPicker,
                                    onSelectRecentImage = { uri -> viewModel.loadSingleImage(uri) },
                                    onClearRecentImages = viewModel::clearRecentImages,
                                    onSelectQuickTool = { tool ->
                                        viewModel.applyQuickToolToCurrentOrRequestPick(tool, launchSinglePicker)
                                    },
                                    onSeeAllTools = { viewModel.navigateTo(AppDestination.TOOLS) },
                                    onDroppedImageUri = { uri -> viewModel.loadSingleImage(uri) }
                                )

                                AppDestination.EDITOR -> EditorScreen(
                                    uiState = uiState,
                                    onPickImage = {
                                        viewModel.setPendingQuickTool(null)
                                        launchSinglePicker()
                                    },
                                    onSelectSubTab = viewModel::selectEditorSubTab,
                                    onWidthPxChanged = viewModel::updateWidthPx,
                                    onHeightPxChanged = viewModel::updateHeightPx,
                                    onPercentageChanged = viewModel::updatePercentage,
                                    onToggleAspectLock = viewModel::toggleAspectRatioLock,
                                    onSelectUnit = viewModel::setResizeUnit,
                                    onSelectDpi = viewModel::setDpi,
                                    onSelectPreset = viewModel::applyResizePreset,
                                    onResetDimensions = viewModel::resetOriginalDimensions,
                                    onQualityChanged = viewModel::setQuality,
                                    onSelectCompressionPreset = viewModel::applyCompressionPreset,
                                    onSelectFormat = viewModel::setOutputFormat,
                                    onSelectCropRatio = viewModel::setCropAspectRatio,
                                    onCropRectChanged = viewModel::updateCropRect,
                                    onRotateCrop = viewModel::rotateCrop,
                                    onFlipHorizontal = viewModel::toggleFlipHorizontal,
                                    onFlipVertical = viewModel::toggleFlipVertical,
                                    onResetCrop = viewModel::resetCrop,
                                    onCustomFileNameChanged = viewModel::setCustomFileName,
                                    onDownloadImage = viewModel::downloadProcessedImage,
                                    onSaveAsDocument = viewModel::requestSaveAsDocument
                                )

                                AppDestination.BULK -> BulkScreen(
                                    items = uiState.bulkItems,
                                    config = uiState.bulkConfig,
                                    isProcessing = uiState.isBulkProcessing,
                                    progress = uiState.bulkProgress,
                                    onAddImages = launchMultiPicker,
                                    onClearQueue = viewModel::clearBulkItems,
                                    onRemoveItem = viewModel::removeBulkItem,
                                    onUpdateConfig = viewModel::updateBulkConfig,
                                    onProcessAll = viewModel::processBulkQueue,
                                    onDownloadSingle = viewModel::downloadSingleBulkItem,
                                    onDownloadAllZip = viewModel::downloadAllBulkAsZip
                                )

                                AppDestination.TOOLS -> ToolsScreen(
                                    themeMode = themeMode,
                                    hasActiveImage = uiState.loadedImage != null,
                                    onSetThemeMode = viewModel::setThemeMode,
                                    onSelectTool = { tool ->
                                        viewModel.applyQuickToolToCurrentOrRequestPick(tool, launchSinglePicker)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun destinationIcon(dest: AppDestination, selected: Boolean) = when (dest) {
    AppDestination.DASHBOARD -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    AppDestination.EDITOR -> if (selected) Icons.Rounded.Tune else Icons.Outlined.Tune
    AppDestination.BULK -> if (selected) Icons.Rounded.Collections else Icons.Outlined.Collections
    AppDestination.TOOLS -> if (selected) Icons.Rounded.AutoAwesomeMosaic else Icons.Outlined.AutoAwesomeMosaic
}

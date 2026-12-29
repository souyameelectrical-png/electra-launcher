package com.electra.launcher

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.app.role.RoleManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.pow

private data class LauncherApp(
    val label: String,
    val packageName: String,
    val icon: ImageBitmap
)

private data class CarFinish(
    val nameResource: Int,
    val color: Color
)

private val carFinishes = listOf(
    CarFinish(R.string.black, Color(0xFF343941)),
    CarFinish(R.string.pearl, Color(0xFFB9BBC0)),
    CarFinish(R.string.graphite, Color(0xFF525B63)),
    CarFinish(R.string.burgundy, Color(0xFF713C43))
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.rgb(9, 11, 15)
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            MaterialTheme {
                ElectraHome()
            }
        }
    }
}

@Composable
private fun ElectraHome() {
    val context = LocalContext.current
    val preferences = remember {
        context.getSharedPreferences("electra_settings", Context.MODE_PRIVATE)
    }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val homeRoleRequest = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {}
    var isOpen by remember { mutableStateOf(false) }
    var appsVisible by remember { mutableStateOf(false) }
    var settingsVisible by remember { mutableStateOf(false) }
    var soundEnabled by remember { mutableStateOf(preferences.getBoolean("sound", true)) }
    var finishIndex by remember {
        mutableIntStateOf(preferences.getInt("finish", 0).coerceIn(carFinishes.indices))
    }
    var search by remember { mutableStateOf("") }
    var clock by remember { mutableStateOf(currentTime()) }
    var apps by remember { mutableStateOf<List<LauncherApp>>(emptyList()) }
    var appsLoaded by remember { mutableStateOf(false) }
    val batteryLevel by rememberBatteryLevel()
    val artwork by rememberVehicleArtwork()
    val finish = carFinishes[finishIndex]

    LaunchedEffect(Unit) {
        while (true) {
            clock = currentTime()
            delay(30_000)
        }
    }
    LaunchedEffect(context) {
        apps = withContext(Dispatchers.IO) { loadLauncherApps(context) }
        appsLoaded = true
    }
    LaunchedEffect(search) {
        if (search.isNotBlank()) isOpen = true
    }
    LaunchedEffect(isOpen) {
        if (isOpen) {
            delay(380)
            appsVisible = true
        } else {
            appsVisible = false
        }
    }

    BackHandler(enabled = settingsVisible || isOpen) {
        if (settingsVisible) settingsVisible = false else isOpen = false
        focusManager.clearFocus()
        keyboard?.hide()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF101319), Color(0xFF090B0F), Color(0xFF050608))
                )
            )
            .safeDrawingPadding()
            .pointerInput(isOpen) {
                var startedInAppPanel = false
                detectVerticalDragGestures(
                    onDragStart = { startedInAppPanel = it.y > size.height * 0.58f },
                    onVerticalDrag = { change, dragAmount ->
                        if (isOpen && !startedInAppPanel && dragAmount > 10f) {
                            isOpen = false
                            change.consume()
                        }
                    }
                )
            }
    ) {
        val screenHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(start = 22.dp, end = 22.dp, top = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(clock, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Light)
                    Spacer(Modifier.width(12.dp))
                    BatteryIndicator(batteryLevel)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SetAsHomeButton {
                        val roleManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            context.getSystemService(RoleManager::class.java)
                        } else {
                            null
                        }
                        val intent = if (
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                            roleManager?.isRoleAvailable(RoleManager.ROLE_HOME) == true
                        ) {
                            roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
                        } else {
                            Intent(Settings.ACTION_HOME_SETTINGS)
                        }
                        try {
                            homeRoleRequest.launch(intent)
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.home_settings_unavailable),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    SettingsButton(onClick = { settingsVisible = true })
                }
            }
            Spacer(Modifier.height(17.dp))
            SearchBox(
                value = search,
                onValueChange = { search = it },
                onSearch = { isOpen = true }
            )
        }

        CarArtwork(
            body = artwork.body,
            door = artwork.door,
            finish = finish,
            isOpen = isOpen,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height((screenHeight * 0.44f).coerceIn(230.dp, 390.dp))
                .clickable(role = Role.Button) {
                    val opening = !isOpen
                    isOpen = opening
                    if (opening && soundEnabled) DoorSound.play(scope)
                    if (opening) {
                        focusManager.clearFocus()
                        keyboard?.hide()
                    }
                }
        )

        AnimatedVisibility(
            visible = !isOpen,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 22.dp),
            enter = fadeIn(tween(300)),
            exit = fadeOut(tween(180))
        ) {
            Text(
                text = stringResource(R.string.open_car),
                color = Color.White.copy(alpha = 0.64f),
                fontSize = 13.sp,
                letterSpacing = 1.1.sp
            )
        }

        val filteredApps = remember(apps, search) {
            if (search.isBlank()) apps
            else apps.filter { it.label.contains(search.trim(), ignoreCase = true) }
        }
        AnimatedVisibility(
            visible = appsVisible,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 17.dp, end = 17.dp, bottom = 14.dp),
            enter = slideInVertically(
                animationSpec = tween(420, easing = FastOutSlowInEasing),
                initialOffsetY = { it }
            ) + fadeIn(tween(300))
        ) {
            val keyboard = LocalSoftwareKeyboardController.current
            Surface(
                color = Color(0xD9181B21),
                shape = RoundedCornerShape(25.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.11f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = screenHeight * 0.43f)
            ) {
                if (filteredApps.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(if (appsLoaded) R.string.no_apps else R.string.loading_apps),
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 14.sp
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 72.dp),
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(filteredApps, key = { _, app -> app.packageName }) { appIndex, app ->
                            AnimatedVisibility(
                                visible = true,
                                enter = fadeIn(tween(260, delayMillis = (appIndex * 26).coerceAtMost(360))) +
                                    scaleIn(tween(340, delayMillis = (appIndex * 26).coerceAtMost(360))) +
                                    slideInVertically(
                                        animationSpec = tween(
                                            380,
                                            delayMillis = (appIndex * 26).coerceAtMost(360),
                                            easing = FastOutSlowInEasing
                                        ),
                                        initialOffsetY = { it / 2 }
                                    )
                            ) {
                                AppTile(app) {
                                    val launchIntent = context.packageManager
                                        .getLaunchIntentForPackage(app.packageName)
                                        ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    if (launchIntent == null) {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.unable_to_launch, app.label),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        try {
                                            context.startActivity(launchIntent)
                                        } catch (_: ActivityNotFoundException) {
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.unable_to_launch, app.label),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (settingsVisible) {
            SettingsDialog(
                soundEnabled = soundEnabled,
                finishIndex = finishIndex,
                onSoundChange = {
                    soundEnabled = it
                    preferences.edit().putBoolean("sound", it).apply()
                },
                onFinishChange = {
                    finishIndex = it
                    preferences.edit().putInt("finish", it).apply()
                },
                onDismiss = { settingsVisible = false }
            )
        }
    }
}

@Composable
private fun SetAsHomeButton(onClick: () -> Unit) {
    Text(
        text = stringResource(R.string.set_as_home),
        color = Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.1f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp)
    )
}

@Composable
private fun SearchBox(
    value: String,
    onValueChange: (String) -> Unit,
    onSearch: () -> Unit
) {
    val keyboard = LocalSoftwareKeyboardController.current
    Surface(
        color = Color.White.copy(alpha = 0.075f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(51.dp)
            .clickable(onClick = onSearch)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SearchGlyph()
            Spacer(Modifier.width(11.dp))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        onSearch()
                        keyboard?.hide()
                    }
                ),
                decorationBox = { innerTextField ->
                    Box {
                        if (value.isEmpty()) {
                            Text(
                                stringResource(R.string.search_apps),
                                color = Color.White.copy(alpha = 0.48f),
                                fontSize = 14.sp
                            )
                        }
                        innerTextField()
                    }
                },
                cursorBrush = Brush.verticalGradient(listOf(Color.White, Color.White)),
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp)
            )
        }
    }
}

@Composable
private fun SettingsButton(onClick: () -> Unit) {
    val label = stringResource(R.string.settings)
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.075f))
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = label
                role = Role.Button
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(19.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(Color.White.copy(alpha = 0.8f), radius = size.minDimension * 0.24f, center = center, style = Stroke(1.5.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.8f), radius = size.minDimension * 0.09f, center = center)
            for (index in 0..7) {
                val angle = index * PI / 4.0
                val start = size.minDimension * 0.34f
                val end = size.minDimension * 0.47f
                drawLine(
                    Color.White.copy(alpha = 0.8f),
                    Offset(center.x + cos(angle).toFloat() * start, center.y + sin(angle).toFloat() * start),
                    Offset(center.x + cos(angle).toFloat() * end, center.y + sin(angle).toFloat() * end),
                    strokeWidth = 1.5.dp.toPx()
                )
            }
        }
    }
}

@Composable
private fun SearchGlyph() {
    Canvas(Modifier.size(19.dp)) {
        val radius = size.minDimension * 0.3f
        drawCircle(Color.White.copy(alpha = 0.65f), radius, Offset(size.width * 0.42f, size.height * 0.42f), style = Stroke(1.6.dp.toPx()))
        drawLine(
            Color.White.copy(alpha = 0.65f),
            Offset(size.width * 0.64f, size.height * 0.64f),
            Offset(size.width * 0.9f, size.height * 0.9f),
            strokeWidth = 1.8.dp.toPx()
        )
    }
}

@Composable
private fun BatteryIndicator(level: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(width = 24.dp, height = 14.dp)) {
            val border = Color.White.copy(alpha = 0.72f)
            drawRoundRect(border, size = Size(size.width * 0.88f, size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()), style = Stroke(1.1.dp.toPx()))
            drawRoundRect(
                Color.White.copy(alpha = 0.84f),
                topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                size = Size((size.width * 0.8f * level.coerceIn(0, 100) / 100f).coerceAtLeast(1.dp.toPx()), size.height - 4.dp.toPx()),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx())
            )
            drawRoundRect(border, topLeft = Offset(size.width * 0.9f, size.height * 0.32f), size = Size(size.width * 0.1f, size.height * 0.36f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx()))
        }
        Spacer(Modifier.width(5.dp))
        Text("$level%", color = Color.White.copy(alpha = 0.74f), fontSize = 11.sp)
    }
}

@Composable
private fun AppTile(app: LauncherApp, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            bitmap = app.icon,
            contentDescription = app.label,
            modifier = Modifier
                .size(45.dp)
                .shadow(8.dp, RoundedCornerShape(13.dp))
                .clip(RoundedCornerShape(13.dp))
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = app.label,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 10.sp,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SettingsDialog(
    soundEnabled: Boolean,
    finishIndex: Int,
    onSoundChange: (Boolean) -> Unit,
    onFinishChange: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.sound))
                    Switch(checked = soundEnabled, onCheckedChange = onSoundChange)
                }
                Text(stringResource(R.string.car_color), style = MaterialTheme.typography.titleSmall)
                carFinishes.forEachIndexed { index, finish ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onFinishChange(index) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = finish.color,
                            shape = CircleShape,
                            modifier = Modifier.size(22.dp),
                            border = if (finishIndex == index) androidx.compose.foundation.BorderStroke(2.dp, Color.White) else null
                        ) {}
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(finish.nameResource))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.done))
            }
        }
    )
}

private data class VehicleArtwork(val body: ImageBitmap?, val door: ImageBitmap?)

@Composable
private fun rememberVehicleArtwork(): androidx.compose.runtime.State<VehicleArtwork> {
    val context = LocalContext.current
    return produceState(VehicleArtwork(null, null), context) {
        value = withContext(Dispatchers.IO) {
            VehicleArtwork(
                body = loadOptionalArtwork(context, "vehicle/body.png"),
                door = loadOptionalArtwork(context, "vehicle/door.png")
            )
        }
    }
}

private fun loadOptionalArtwork(context: Context, fileName: String): ImageBitmap? =
    try {
        context.assets.open(fileName).use { stream ->
            android.graphics.BitmapFactory.decodeStream(stream)?.asImageBitmap()
        }
    } catch (_: java.io.FileNotFoundException) {
        null
    }

@Composable
private fun CarArtwork(
    body: ImageBitmap?,
    door: ImageBitmap?,
    finish: CarFinish,
    isOpen: Boolean,
    modifier: Modifier = Modifier
) {
    val doorRotation by animateFloatAsState(
        targetValue = if (isOpen) -57f else 0f,
        animationSpec = tween(520, easing = FastOutSlowInEasing),
        label = "doorRotation"
    )
    Box(modifier) {
        if (body != null && door != null) {
            val finishFilter = ColorFilter.tint(finish.color, blendMode = BlendMode.Modulate)
            Image(
                bitmap = body,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                colorFilter = finishFilter
            )
            Image(
                bitmap = door,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationY = doorRotation
                        transformOrigin = TransformOrigin(0.63f, 0.52f)
                        cameraDistance = 13f * density
                    },
                colorFilter = finishFilter
            )
        } else {
            Canvas(Modifier.fillMaxSize()) {
                drawShowroomCar(finish.color)
            }
            Canvas(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationY = doorRotation
                        transformOrigin = TransformOrigin(0.63f, 0.52f)
                        cameraDistance = 13f * density
                    }
            ) {
                drawDoor(finish.color)
            }
        }
        if (isOpen) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.76f)
                    .height(1.dp)
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.25f), Color.Transparent)))
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawShowroomCar(finish: Color) {
    val w = size.width
    val h = size.height
    val tireY = h * 0.71f
    val body = Path().apply {
        moveTo(w * 0.055f, h * 0.64f)
        cubicTo(w * 0.07f, h * 0.56f, w * 0.1f, h * 0.47f, w * 0.18f, h * 0.44f)
        lineTo(w * 0.34f, h * 0.39f)
        cubicTo(w * 0.39f, h * 0.31f, w * 0.43f, h * 0.22f, w * 0.53f, h * 0.22f)
        lineTo(w * 0.68f, h * 0.22f)
        cubicTo(w * 0.76f, h * 0.23f, w * 0.82f, h * 0.37f, w * 0.87f, h * 0.43f)
        lineTo(w * 0.94f, h * 0.47f)
        cubicTo(w * 0.97f, h * 0.5f, w * 0.98f, h * 0.57f, w * 0.98f, h * 0.65f)
        lineTo(w * 0.96f, h * 0.73f)
        lineTo(w * 0.88f, h * 0.75f)
        cubicTo(w * 0.87f, h * 0.58f, w * 0.79f, h * 0.55f, w * 0.73f, h * 0.56f)
        cubicTo(w * 0.67f, h * 0.57f, w * 0.65f, h * 0.65f, w * 0.65f, h * 0.73f)
        lineTo(w * 0.39f, h * 0.73f)
        cubicTo(w * 0.37f, h * 0.57f, w * 0.29f, h * 0.55f, w * 0.23f, h * 0.56f)
        cubicTo(w * 0.17f, h * 0.57f, w * 0.15f, h * 0.65f, w * 0.15f, h * 0.73f)
        lineTo(w * 0.065f, h * 0.72f)
        close()
    }
    drawOval(
        Brush.radialGradient(
            listOf(Color(0xC0000000), Color(0x00000000)),
            center = Offset(w * 0.52f, h * 0.78f),
            radius = w * 0.47f
        ),
        topLeft = Offset(w * 0.05f, h * 0.66f),
        size = Size(w * 0.91f, h * 0.21f)
    )
    drawPath(
        body,
        Brush.verticalGradient(
            listOf(finish.copy(red = (finish.red * 1.6f).coerceAtMost(1f), green = (finish.green * 1.55f).coerceAtMost(1f), blue = (finish.blue * 1.55f).coerceAtMost(1f)), finish, Color(0xFF111419)),
            startY = h * 0.32f,
            endY = h * 0.76f
        )
    )
    val glass = Brush.verticalGradient(listOf(Color(0xFF38434C), Color(0xFF111820)), startY = h * 0.24f, endY = h * 0.46f)
    val windshield = Path().apply {
        moveTo(w * 0.38f, h * 0.4f)
        lineTo(w * 0.445f, h * 0.265f)
        quadraticTo(w * 0.46f, h * 0.24f, w * 0.51f, h * 0.24f)
        lineTo(w * 0.53f, h * 0.4f)
        close()
    }
    val rearWindow = Path().apply {
        moveTo(w * 0.55f, h * 0.24f)
        lineTo(w * 0.67f, h * 0.24f)
        quadraticTo(w * 0.7f, h * 0.24f, w * 0.72f, h * 0.27f)
        lineTo(w * 0.8f, h * 0.4f)
        lineTo(w * 0.57f, h * 0.4f)
        close()
    }
    drawPath(windshield, glass)
    drawPath(rearWindow, glass)
    drawLine(Color.White.copy(alpha = 0.17f), Offset(w * 0.35f, h * 0.425f), Offset(w * 0.83f, h * 0.425f), h * 0.006f)
    drawRoundRect(Color(0xFF080A0D), Offset(w * 0.06f, h * 0.66f), Size(w * 0.91f, h * 0.1f), androidx.compose.ui.geometry.CornerRadius(h * 0.03f))
    drawRoundRect(Color(0xFF101317), Offset(w * 0.92f, h * 0.53f), Size(w * 0.06f, h * 0.13f), androidx.compose.ui.geometry.CornerRadius(h * 0.02f))
    drawRoundRect(Color(0xFFE6E1D8), Offset(w * 0.887f, h * 0.49f), Size(w * 0.065f, h * 0.018f), androidx.compose.ui.geometry.CornerRadius(h * 0.01f))
    drawRoundRect(Color(0xFFC52231), Offset(w * 0.07f, h * 0.49f), Size(w * 0.035f, h * 0.04f), androidx.compose.ui.geometry.CornerRadius(h * 0.01f))
    drawLine(Color.White.copy(alpha = 0.32f), Offset(w * 0.16f, h * 0.53f), Offset(w * 0.22f, h * 0.53f), h * 0.006f)
    drawLine(Color.White.copy(alpha = 0.32f), Offset(w * 0.67f, h * 0.53f), Offset(w * 0.72f, h * 0.53f), h * 0.006f)
    drawCircle(Color(0xFF07090C), h * 0.133f, Offset(w * 0.29f, tireY))
    drawCircle(Color(0xFF07090C), h * 0.133f, Offset(w * 0.79f, tireY))
    drawCircle(Color(0xFF555A60), h * 0.091f, Offset(w * 0.29f, tireY), style = Stroke(h * 0.009f))
    drawCircle(Color(0xFF555A60), h * 0.091f, Offset(w * 0.79f, tireY), style = Stroke(h * 0.009f))
    drawCircle(Color(0xFF191D22), h * 0.061f, Offset(w * 0.29f, tireY))
    drawCircle(Color(0xFF191D22), h * 0.061f, Offset(w * 0.79f, tireY))
    for (wheelX in listOf(w * 0.29f, w * 0.79f)) {
        drawCircle(Color(0xFF8A8F95), h * 0.014f, Offset(wheelX, tireY))
        for (spoke in 0..5) {
            val angle = spoke * PI / 3.0
            drawLine(
                Color(0xFF747A82),
                Offset(wheelX, tireY),
                Offset(wheelX + cos(angle).toFloat() * h * 0.047f, tireY + sin(angle).toFloat() * h * 0.047f),
                h * 0.006f
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDoor(finish: Color) {
    val w = size.width
    val h = size.height
    val door = Path().apply {
        moveTo(w * 0.394f, h * 0.425f)
        lineTo(w * 0.558f, h * 0.425f)
        lineTo(w * 0.558f, h * 0.656f)
        quadraticTo(w * 0.555f, h * 0.677f, w * 0.535f, h * 0.681f)
        lineTo(w * 0.395f, h * 0.675f)
        close()
    }
    drawPath(door, Brush.verticalGradient(listOf(finish.copy(red = (finish.red * 1.65f).coerceAtMost(1f), green = (finish.green * 1.6f).coerceAtMost(1f), blue = (finish.blue * 1.6f).coerceAtMost(1f)), finish, Color(0xFF14171B)), startY = h * 0.42f, endY = h * 0.69f))
    val doorWindow = Path().apply {
        moveTo(w * 0.399f, h * 0.414f)
        lineTo(w * 0.433f, h * 0.286f)
        quadraticTo(w * 0.438f, h * 0.267f, w * 0.458f, h * 0.266f)
        lineTo(w * 0.508f, h * 0.266f)
        quadraticTo(w * 0.524f, h * 0.267f, w * 0.53f, h * 0.284f)
        lineTo(w * 0.55f, h * 0.414f)
        close()
    }
    drawPath(doorWindow, Brush.verticalGradient(listOf(Color(0xFF3A454E), Color(0xFF111820)), startY = h * 0.26f, endY = h * 0.42f))
    drawPath(doorWindow, Color.White.copy(alpha = 0.2f), style = Stroke(width = 1.dp.toPx()))
    drawPath(door, Color.White.copy(alpha = 0.32f), style = Stroke(width = 1.dp.toPx()))
    drawLine(Color.White.copy(alpha = 0.23f), Offset(w * 0.4f, h * 0.442f), Offset(w * 0.55f, h * 0.442f), h * 0.004f)
    drawRoundRect(Color(0xFFADB0B3), Offset(w * 0.519f, h * 0.49f), Size(w * 0.029f, h * 0.008f), androidx.compose.ui.geometry.CornerRadius(h * 0.006f))
    drawLine(Color.Black.copy(alpha = 0.35f), Offset(w * 0.398f, h * 0.652f), Offset(w * 0.551f, h * 0.66f), h * 0.004f)
}

@Composable
private fun rememberBatteryLevel(): androidx.compose.runtime.State<Int> {
    val context = LocalContext.current
    val batteryLevel = remember(context) { mutableIntStateOf(currentBatteryLevel(context)) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                batteryLevel.intValue = batteryFromIntent(intent)
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_EXPORTED
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
    return batteryLevel
}

private fun currentBatteryLevel(context: Context): Int =
    batteryFromIntent(context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))

private fun batteryFromIntent(intent: Intent?): Int {
    val level = intent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
    return if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else 0
}

private suspend fun loadLauncherApps(context: Context): List<LauncherApp> {
    val packageManager = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val activities = if (android.os.Build.VERSION.SDK_INT >= 33) {
        packageManager.queryIntentActivities(
            launcherIntent,
            PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
        )
    } else {
        @Suppress("DEPRECATION")
        packageManager.queryIntentActivities(launcherIntent, PackageManager.MATCH_DEFAULT_ONLY)
    }
    return activities
        .map { info ->
            LauncherApp(
                label = info.loadLabel(packageManager).toString(),
                packageName = info.activityInfo.packageName,
                icon = info.loadIcon(packageManager).toBitmap(96, 96).asImageBitmap()
            )
        }
        .distinctBy { it.packageName }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
}

private fun currentTime(): String =
    SimpleDateFormat("h:mm", Locale.getDefault()).format(Date())

private object DoorSound {
    fun play(scope: kotlinx.coroutines.CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            val sampleRate = 22_050
            val samples = (sampleRate * 0.24f).toInt()
            val pcm = ShortArray(samples)
            for (index in pcm.indices) {
                val progress = index.toFloat() / samples
                val envelope = (1f - progress).coerceAtLeast(0f).pow(1.7f)
                val frequency = 430f - 280f * progress
                val swoosh = sin(2.0 * PI * frequency * index / sampleRate).toFloat() * envelope * 0.22f
                val latchEnvelope = if (progress in 0.73f..0.87f) 1f - kotlin.math.abs(progress - 0.79f) / 0.08f else 0f
                val latch = sin(2.0 * PI * 105.0 * index / sampleRate).toFloat() * latchEnvelope * 0.38f
                pcm[index] = ((swoosh + latch).coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            try {
                track.write(pcm, 0, pcm.size)
                track.play()
                delay(280)
                track.stop()
            } finally {
                track.release()
            }
        }
    }
}

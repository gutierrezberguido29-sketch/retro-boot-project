package com.example

import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import coil.compose.SubcomposeAsyncImage
import com.example.db.UserProfile
import com.example.db.UserWidgetState
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MainAppFlow()
            }
        }
    }
}

@Composable
fun MainAppFlow() {
    val context = LocalContext.current
    val viewModel: ProfileViewModel = viewModel()
    val navState by viewModel.currentNavigationState.collectAsStateWithLifecycle()
    val activeUser by viewModel.activeUser.collectAsStateWithLifecycle()
    val widgetState by viewModel.activeUserWidgetState.collectAsStateWithLifecycle()
    val profiles by viewModel.allProfiles.collectAsStateWithLifecycle()

    // Sync execution permissions in view model on launch
    LaunchedEffect(Unit) {
        viewModel.updatePermissionsStatus(
            camera = hasPermission(context, android.Manifest.permission.CAMERA),
            audio = hasPermission(context, android.Manifest.permission.RECORD_AUDIO),
            notifications = if (Build.VERSION.SDK_INT >= 33) {
                hasPermission(context, android.Manifest.permission.POST_NOTIFICATIONS)
            } else true,
            location = hasPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        when (navState) {
            is NavigationState.Permissions -> {
                PermissionRequestScreen(viewModel = viewModel)
            }
            is NavigationState.BootDiagnostics -> {
                VintageBootScreen(viewModel = viewModel)
            }
            is NavigationState.ProfileSelection -> {
                ProfileSelectionScreen(profiles = profiles, viewModel = viewModel)
            }
            is NavigationState.CreateProfile -> {
                CreateProfileScreen(viewModel = viewModel)
            }
            is NavigationState.EnterPassword -> {
                val state = navState as NavigationState.EnterPassword
                PasswordEntryScreen(profile = state.profile, viewModel = viewModel)
            }
            is NavigationState.MainApp -> {
                activeUser?.let { user ->
                    MainUserWorkspace(
                        user = user,
                        widgetState = widgetState,
                        profiles = profiles,
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}

// Helper to inspect permissions dynamically
fun hasPermission(context: Context, permission: String): Boolean {
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

// ----------------------------------------------------
// SCREEN 1: Runtime Permission Requests Screen
// ----------------------------------------------------
@Composable
fun PermissionRequestScreen(viewModel: ProfileViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val permissionsToRequest = mutableListOf(
        android.Manifest.permission.CAMERA,
        android.Manifest.permission.RECORD_AUDIO,
        android.Manifest.permission.ACCESS_FINE_LOCATION,
        android.Manifest.permission.ACCESS_COARSE_LOCATION
    ).apply {
        if (Build.VERSION.SDK_INT >= 33) {
            add(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()

    val activityResultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val camera = results[android.Manifest.permission.CAMERA] ?: false
        val audio = results[android.Manifest.permission.RECORD_AUDIO] ?: false
        val notifications = if (Build.VERSION.SDK_INT >= 33) {
            results[android.Manifest.permission.POST_NOTIFICATIONS] ?: false
        } else true
        val location = (results[android.Manifest.permission.ACCESS_FINE_LOCATION] ?: false) ||
                (results[android.Manifest.permission.ACCESS_COARSE_LOCATION] ?: false)

        viewModel.updatePermissionsStatus(camera, audio, notifications, location)
        viewModel.navigateTo(NavigationState.BootDiagnostics)
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Seguridad",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "PERMISOS DEL SISTEMA",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Para virtualizar correctamente el entorno retro y analizar los componentes físicos de su dispositivo, requerimos autorizar varios canales funcionales.",
                color = Color(0xFFCAC4D0),
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Info rows
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    PermissionExplanationItem(
                        icon = Icons.Default.Warning,
                        title = "Interfaz Óptica (Cámara)",
                        desc = "Analiza el espectro visual de la matriz."
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(vertical = 8.dp))
                    PermissionExplanationItem(
                        icon = Icons.Default.Warning,
                        title = "Interfaz de Audio (Micrófono)",
                        desc = "Verifica los decibelios de frecuencias externas."
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(vertical = 8.dp))
                    PermissionExplanationItem(
                        icon = Icons.Default.Warning,
                        title = "Localización Espacial",
                        desc = "Ubica las variables atmosféricas locales."
                    )
                }
            }

            Spacer(modifier = Modifier.height(40.dp))

            Button(
                onClick = {
                    activityResultLauncher.launch(permissionsToRequest)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("grant_permissions_button")
            ) {
                Text(
                    text = "CONCEDER ACCESO (REQUERIDO)",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            TextButton(
                onClick = {
                    viewModel.navigateTo(NavigationState.BootDiagnostics)
                },
                modifier = Modifier.testTag("skip_permissions_button")
            ) {
                Text(
                    text = "Omitir y continuar análisis incompleto",
                    color = Color(0xFF938F99),
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
fun PermissionExplanationItem(icon: ImageVector, title: String, desc: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(title, color = MaterialTheme.colorScheme.onBackground, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(desc, color = Color(0xFFCAC4D0), fontSize = 12.sp)
        }
    }
}

// ----------------------------------------------------
// SCREEN 2: Vintage Retro Boot Screen (Old Computer Emulation)
// ----------------------------------------------------
@Composable
fun VintageBootScreen(viewModel: ProfileViewModel) {
    val coroutineScope = rememberCoroutineScope()
    val profiles by viewModel.allProfiles.collectAsStateWithLifecycle()

    val cameraOn by viewModel.cameraPermissionGranted.collectAsStateWithLifecycle()
    val audioOn by viewModel.audioPermissionGranted.collectAsStateWithLifecycle()
    val locationOn by viewModel.locationPermissionGranted.collectAsStateWithLifecycle()
    val notifyOn by viewModel.notificationsPermissionGranted.collectAsStateWithLifecycle()

    val logs = remember { mutableStateListOf<String>() }
    var bootCompleted by remember { mutableStateOf(false) }
    var showBetaDialog by remember { mutableStateOf(false) }

    // System properties
    val cpuCores = remember { Runtime.getRuntime().availableProcessors() }
    val maxHeapMemory = remember { Runtime.getRuntime().maxMemory() / (1024 * 1024) }
    val timeStamp = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date()) }

    // Add boot lines sequentially to emulate BIOS load sequence
    LaunchedEffect(Unit) {
        val bootSequence = listOf(
            "SYSTEM LOADER V1.0.88 - READY",
            "ROM BIOS COPYRIGHT (C) 1983-1991 SYSTEM CORP.",
            "RUNNING CHIP METRICS DIAGNOSTICS...",
            "DIAG: CPU CORE ENGINE -> DETECTED [ $cpuCores ACTIVE CORES ]",
            "DIAG: SYSTEM TRANSIENT VIRT HEAD -> $maxHeapMemory MB OK",
            "VIRT TIMESPACE COORD -> [ $timeStamp ]",
            "INITIALIZING SECURITY DECTECTORS AND PERMISSIONS...",
            "DECT: PERM.CAMERA -> " + if (cameraOn) "SUCCESS (GRANTED)" else "WARNING (DENIED BY HOST)",
            "DECT: PERM.AUDIO -> " + if (audioOn) "SUCCESS (GRANTED)" else "WARNING (DENIED BY HOST)",
            "DECT: PERM.LOCATION -> " + if (locationOn) "SUCCESS (GRANTED)" else "WARNING (DENIED BY HOST)",
            "DECT: PERM.NOTIFICATIONS -> " + if (notifyOn) "ACTIVE" else "SILENCED",
            "CHECKING FILE DIRECTORIES...",
            "CREATING SECURE SHADOW BUFFERS...",
            "VALIDATING LOCAL CHIPS AND SQLite REGISTRY... PASS",
            "SYSTEM STACK STABLE.",
            "BOOT SEQUENCING COMPLETED SUCCESSFULLY."
        )

        for (line in bootSequence) {
            delay(280) // Timing simulation
            logs.add(line)
        }
        bootCompleted = true
        delay(400)
        showBetaDialog = true
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color.Black)
                .drawBehind {
                    // Vintage CRT Horizontal Scanline overlay configuration with elegant lavender glow
                    val scanlineWidth = 4.dp.toPx()
                    val count = (size.height / scanlineWidth).toInt()
                    for (i in 0 until count step 2) {
                        drawRect(
                            color = Color(0xFFD0BCFF).copy(alpha = 0.06f),
                            topLeft = Offset(0f, i * scanlineWidth),
                            size = Size(size.width, scanlineWidth)
                        )
                    }
                }
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                // Retro title
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "RETRO SYSTEM V1.0.0",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(if (bootCompleted) MaterialTheme.colorScheme.primary else Color.Red, CircleShape)
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), thickness = 1.dp, modifier = Modifier.padding(vertical = 12.dp))

                // Diagnostic feedback printing
                logs.forEach { log ->
                    var isWarning = log.contains("WARNING")
                    var isSuccess = log.contains("SUCCESS") || log.contains("PASS")
                    var color = when {
                        isWarning -> Color(0xFFFFB000)
                        isSuccess -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onBackground
                    }
                    Text(
                        text = "> $log",
                        color = color,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                if (bootCompleted) {
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "[SISTEMA LISTO para inicializar transición de seguridad.]",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = { showBetaDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("vintage_continue_button")
                    ) {
                        Text(
                            text = "CONTINUAR ACCESO SYSTEM.EXE",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // High custom authenticity Beta Warning popup
            if (showBetaDialog) {
                Dialog(onDismissRequest = { }) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Advertencia Beta",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "¡ADVERTENCIA BETA!",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Esta aplicación experimental se encuentra actualmente en FASE BETA de pruebas.\n\n" +
                                        "El código continúa evolucionando, realizándose ajustes dinámicos continuos y optimizaciones de seguridad.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Button(
                                onClick = {
                                    showBetaDialog = false
                                    // Navigate to profiles selection or build a profile if empty
                                    if (profiles.isNotEmpty()) {
                                        viewModel.navigateTo(NavigationState.ProfileSelection)
                                    } else {
                                        viewModel.navigateTo(NavigationState.CreateProfile)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dismiss_beta_button")
                            ) {
                                Text(
                                    text = "[ CARGAR TRANSICIÓN MINIMALISTA ]",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------
// SCREEN 3: Minimalist Profile Selection Grid
// ----------------------------------------------------
@Composable
fun RetroSystemHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "[SYS_READY]",
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            )
            Text(
                text = "CPU_OK: 32.4°C",
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            )
            Text(
                text = "RAM: 16GB_PASS",
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            )
        }
        Text(
            text = "v0.9.2-BETA",
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp
        )
    }
}

@Composable
fun ProfileSelectionScreen(profiles: List<UserProfile>, viewModel: ProfileViewModel) {
    Scaffold(
        topBar = { RetroSystemHeader() },
        contentWindowInsets = WindowInsets.safeDrawing,
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "RETRO SYSTEM",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 2.sp,
                fontFamily = FontFamily.Monospace
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Identificación de Perfil",
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Light,
                fontSize = 28.sp,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Seleccione una de las identidades registradas para desbloquear",
                color = Color(0xFFCAC4D0),
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp, bottom = 32.dp)
            )

            // Dynamic Profiles list or single grid representation
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(profiles) { p ->
                        ProfileSelectionCard(profile = p, onClick = {
                            viewModel.selectProfileToLogin(p)
                        })
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Action to create custom profile
            Button(
                onClick = { viewModel.navigateTo(NavigationState.CreateProfile) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("go_to_new_profile_button")
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Añadir Nuevo Perfil",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun ProfileSelectionCard(profile: UserProfile, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp)
            .clickable(onClick = onClick)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            AvatarDisplay(
                preset = profile.avatarPreset,
                customUriStr = profile.customAvatarUri,
                size = 52.dp
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.username,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = "Perfil local protegido",
                    color = Color(0xFFCAC4D0),
                    fontSize = 12.sp
                )
            }

            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = Color(0xFFCAC4D0),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

// ----------------------------------------------------
// SCREEN 4: Create User Profile Screen
// ----------------------------------------------------
@Composable
fun CreateProfileScreen(viewModel: ProfileViewModel) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var selectedPreset by remember { mutableStateOf(1) }
    var customImageUriStr by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val contentResolverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            customImageUriStr = it.toString()
            selectedPreset = 0 // Represents custom uploaded photo
        }
    }

    Scaffold(
        topBar = { RetroSystemHeader() },
        contentWindowInsets = WindowInsets.safeDrawing,
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        // Go back list or prompt
                        viewModel.logout()
                    },
                    modifier = Modifier.testTag("back_to_selection_button")
                ) {
                    Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Regresar", tint = MaterialTheme.colorScheme.onBackground)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Crear Nuevo Perfil",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Avatar selection segment
            Text(
                text = "Seleccione su avatar de identidad",
                color = Color(0xFFCAC4D0),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Custom photo + dynamic presets chooser
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Preset options list (1 to 6)
                Box(
                    modifier = Modifier.size(90.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AvatarDisplay(
                        preset = if (selectedPreset > 0) selectedPreset else 1,
                        customUriStr = customImageUriStr,
                        size = 80.dp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Buttons for choosing image or presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Button(
                    onClick = { contentResolverPicker.launch("image/*") },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Text("Cargar Foto", color = MaterialTheme.colorScheme.onBackground, fontSize = 12.sp)
                }

                Button(
                    onClick = {
                        // Switch presets cleanly
                        selectedPreset = if (selectedPreset >= 6) 1 else selectedPreset + 1
                        customImageUriStr = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Text("Siguiente Preset", color = MaterialTheme.colorScheme.onBackground, fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Form inputs
            OutlinedTextField(
                value = username,
                onValueChange = {
                    username = it
                    errorMessage = null
                },
                label = { Text("Nombre de Usuario") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                    unfocusedLabelColor = Color(0xFFCAC4D0),
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_username_input")
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    errorMessage = null
                },
                label = { Text("Contraseña de Acceso") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                    unfocusedLabelColor = Color(0xFFCAC4D0),
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_password_input")
            )

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(48.dp))

            Button(
                onClick = {
                    viewModel.createAndLoginProfile(
                        username = username,
                        pword = password,
                        avatar = if (selectedPreset > 0) selectedPreset else 1,
                        customUri = customImageUriStr,
                        onSuccess = {
                            // Automatically logs in and goes to dashboard
                        },
                        onError = { error ->
                            errorMessage = error
                        }
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("create_profile_submit_button")
            ) {
                Text("Registrar e Iniciar Sesión", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ----------------------------------------------------
// SCREEN 5: Password Password Secure Screen
// ----------------------------------------------------
@Composable
fun PasswordEntryScreen(profile: UserProfile, viewModel: ProfileViewModel) {
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isError by remember { mutableStateOf(false) }
    var showSuccessBanner by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = { RetroSystemHeader() },
        contentWindowInsets = WindowInsets.safeDrawing,
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            IconButton(
                onClick = { viewModel.logout() },
                modifier = Modifier
                    .align(Alignment.Start)
                    .testTag("back_profile_lock_button")
            ) {
                Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Cambiar Perfil", tint = MaterialTheme.colorScheme.onBackground)
            }

            Spacer(modifier = Modifier.weight(0.3f))

            AvatarDisplay(
                preset = profile.avatarPreset,
                customUriStr = profile.customAvatarUri,
                size = 110.dp
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = profile.username,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp
            )

            Text(
                text = "Identidad Identificada. Introduzca clave de seguridad.",
                color = Color(0xFFCAC4D0),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp, bottom = 28.dp)
            )

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    isError = false
                },
                label = { Text("Contraseña") },
                singleLine = true,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                    unfocusedLabelColor = Color(0xFFCAC4D0),
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                trailingIcon = {
                    val image = if (passwordVisible) Icons.Default.Warning else Icons.Default.Lock
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(imageVector = image, contentDescription = null, tint = Color(0xFFCAC4D0))
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("password_verify_input")
            )

            if (isError) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Contraseña incorrecta. Inténtelo de nuevo.",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = {
                    viewModel.attemptLogin(
                        profile = profile,
                        pword = password,
                        onSuccess = {
                            // Show dynamic auth green feedback then transition
                            scope.launch {
                                showSuccessBanner = true
                                delay(1200)
                                showSuccessBanner = false
                                viewModel.navigateTo(NavigationState.MainApp)
                            }
                        },
                        onError = {
                            isError = true
                        }
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("validate_password_button")
            ) {
                Text(
                    text = "VERIFICAR IDENTIDAD",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            Spacer(modifier = Modifier.weight(0.7f))

            // Custom green feedback banner reflecting Verified Authentication
            AnimatedVisibility(
                visible = showSuccessBanner,
                enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { it })
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF2E7D32)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .border(1.dp, Color(0xFF4CAF50), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Autenticación verificada",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Autenticación verificada",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// Global drawing modifier support for layout border dashes matching Elegant Dark
val StrokeCompound = BorderStroke(
    width = 2.dp,
    brush = Brush.linearGradient(
        colors = listOf(Color(0xFF49454F), Color(0xFF2B2930))
    )
)

// ----------------------------------------------------
// SCREEN 6: Clean Minimalist Main App Screen
// ----------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainUserWorkspace(
    user: UserProfile,
    widgetState: UserWidgetState?,
    profiles: List<UserProfile>,
    viewModel: ProfileViewModel
) {
    var showProfileSheet by remember { mutableStateOf(false) }
    var showAddWidgetDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { RetroSystemHeader() },
        contentWindowInsets = WindowInsets.safeDrawing,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddWidgetDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .padding(bottom = 16.dp, end = 8.dp)
                    .testTag("add_widget_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Añadir Widget",
                    modifier = Modifier.size(24.dp)
                )
            }
        },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .padding(24.dp)
        ) {
            // Workspace Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Hola,",
                        color = Color(0xFFCAC4D0),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${user.username} ⚡",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                // Profile Image Top Right Button
                IconButton(
                    onClick = { showProfileSheet = true },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        .testTag("top_right_profile_button")
                ) {
                    AvatarDisplay(
                        preset = user.avatarPreset,
                        customUriStr = user.customAvatarUri,
                        size = 52.dp
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Body Workspace Panel (Styled in custom Elegant Dark containers)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Decide content depending on widgetState
                    if (widgetState != null && widgetState.isBetaWidgetAdded) {
                        Column(
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("beta_widget_card")
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(8.dp)
                                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                                    .padding(24.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "BETA",
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = "System Warning",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = "Esta sección del sistema está activa bajo control beta de depuración. El motor de sincronización de widgets se encuentra listo.",
                                        fontSize = 13.sp,
                                        color = Color(0xFFCAC4D0),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        // Ambient Empty State matching Elegant Dark specs
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(StrokeCompound, RoundedCornerShape(28.dp))
                                .padding(24.dp)
                                .testTag("empty_workspace_placeholder")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("+", color = MaterialTheme.colorScheme.primary, fontSize = 24.sp)
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Sin widgets activos disponibles",
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Presione el botón '+' en la esquina inferior derecha para agregar widgets disponibles.",
                                color = Color(0xFF938F99),
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 6.dp, start = 16.dp, end = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal to handle dynamic adding of widgets (FAB Dialog)
    if (showAddWidgetDialog) {
        val isAdded = widgetState?.isBetaWidgetAdded ?: false

        Dialog(onDismissRequest = { showAddWidgetDialog = false }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = "Widgets Disponibles",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Beta Status Widget",
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Despliega una tarjeta del estado experimental.",
                                    color = Color(0xFFCAC4D0),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = {
                            viewModel.toggleBetaWidget(userId = user.id, isEnabled = !isAdded)
                            showAddWidgetDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isAdded) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary,
                            contentColor = if (isAdded) Color.White else MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("toggle_beta_widget_btn")
                    ) {
                        Text(
                            text = if (isAdded) "Eliminar Widget Beta" else "Agregar Widget Beta",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    TextButton(
                        onClick = { showAddWidgetDialog = false },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cerrar", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }

    // Modal to handle Profile Details and switches (User Account Options panel)
    if (showProfileSheet) {
        var editingUsername by remember { mutableStateOf(user.username) }
        var editingPassword by remember { mutableStateOf(user.password) }
        var isEditing by remember { mutableStateOf(false) }

        var customImageUriStr by remember { mutableStateOf<String?>(null) }
        val avatarPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent()
        ) { uri: Uri? ->
            uri?.let {
                customImageUriStr = it.toString()
                viewModel.updateProfile(user.copy(customAvatarUri = it.toString()))
            }
        }

        Dialog(onDismissRequest = { showProfileSheet = false }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp)),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ajustes de Perfil",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        IconButton(onClick = { showProfileSheet = false }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Cerrar", tint = MaterialTheme.colorScheme.onBackground)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    AvatarDisplay(
                        preset = user.avatarPreset,
                        customUriStr = user.customAvatarUri,
                        size = 80.dp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    TextButton(onClick = { avatarPicker.launch("image/*") }) {
                        Text("Cambiar Foto de Perfil", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (isEditing) {
                        OutlinedTextField(
                            value = editingUsername,
                            onValueChange = { editingUsername = it },
                            label = { Text("Usuario") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                focusedLabelColor = MaterialTheme.colorScheme.primary,
                                unfocusedLabelColor = Color(0xFFCAC4D0),
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = editingPassword,
                            onValueChange = { editingPassword = it },
                            label = { Text("Contraseña") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                focusedLabelColor = MaterialTheme.colorScheme.primary,
                                unfocusedLabelColor = Color(0xFFCAC4D0),
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row {
                            Button(
                                onClick = {
                                    viewModel.updateProfile(user.copy(username = editingUsername, password = editingPassword))
                                    isEditing = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Guardar", color = MaterialTheme.colorScheme.onPrimary)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Button(
                                onClick = { isEditing = false },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Cancelar", color = MaterialTheme.colorScheme.onBackground)
                            }
                        }
                    } else {
                        Text(
                            text = user.username,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Contraseña: ••••••••",
                            fontSize = 13.sp,
                            color = Color(0xFFCAC4D0),
                            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                        )
                        Button(
                            onClick = { isEditing = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Editar Credenciales", color = MaterialTheme.colorScheme.onBackground)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 20.dp))

                    // Switch accounts listings (Multiple Account list selector)
                    Text(
                        text = "Cambiar de Perfil Escrito",
                        color = Color(0xFFCAC4D0),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.Start)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        profiles.filter { it.id != user.id }.forEach { otherProfile ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showProfileSheet = false
                                        viewModel.selectProfileToLogin(otherProfile)
                                    }
                                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.Start,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarDisplay(
                                    preset = otherProfile.avatarPreset,
                                    customUriStr = otherProfile.customAvatarUri,
                                    size = 32.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = otherProfile.username,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = Color(0xFFCAC4D0),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        // Option to add new profile directly standard
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showProfileSheet = false
                                    viewModel.navigateTo(NavigationState.CreateProfile)
                                }
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Añadir Perfil Alternativo", color = MaterialTheme.colorScheme.onBackground, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 12.dp))

                    // Delete Profile option & Logout
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = {
                                showProfileSheet = false
                                viewModel.deleteProfile(user)
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(imageVector = Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Eliminar Perfil", fontSize = 13.sp)
                        }

                        Button(
                            onClick = {
                                showProfileSheet = false
                                viewModel.logout()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Cerrar Sesión", color = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------
// reusable custom Avatar Display
// ----------------------------------------------------
@Composable
fun AvatarDisplay(preset: Int, customUriStr: String?, size: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFFCBD5E1), Color(0xFF94A3B8))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (!customUriStr.isNullOrEmpty()) {
            SubcomposeAsyncImage(
                model = customUriStr,
                contentDescription = "Avatar de Usuario",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
                error = {
                    // Fallback representation
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(size / 2)
                    )
                }
            )
        } else {
            // Draw stunning, futuristic abstract vector representations depending on preset id
            when (preset) {
                1 -> {
                    // Preset 1: Tech Monitor Outline
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0F172A)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(size * 0.6f)
                        )
                    }
                }
                2 -> {
                    // Preset 2: Purple Cyber Spark
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF4A0E4E)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color(0xFFE0AAFF),
                            modifier = Modifier.size(size * 0.55f)
                        )
                    }
                }
                3 -> {
                    // Preset 3: Radiant Amber Star
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF78350F)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(size * 0.55f)
                        )
                    }
                }
                4 -> {
                    // Preset 4: Emerald Shield
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF064E3B)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = Color(0xFF34D399),
                            modifier = Modifier.size(size * 0.55f)
                        )
                    }
                }
                5 -> {
                    // Preset 5: Deep Blue Sea
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF1E3A8A)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = null,
                            tint = Color(0xFF93C5FD),
                            modifier = Modifier.size(size * 0.6f)
                        )
                    }
                }
                else -> {
                    // Preset 6: Cyber Pink
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF881337)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = Color(0xFFFDA4AF),
                            modifier = Modifier.size(size * 0.6f)
                        )
                    }
                }
            }
        }
    }
}

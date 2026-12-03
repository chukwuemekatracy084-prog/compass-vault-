package com.compassvault

import android.content.Intent
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.provider.Settings
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.delay

private val Ink = Color(0xFF071116)
private val Panel = Color(0xFF10232B)
private val Mint = Color(0xFF7ED9C1)
private val Muted = Color(0xFF9CB3B8)

data class LaunchableApp(val label: String, val packageName: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(7, 17, 22)
        window.navigationBarColor = android.graphics.Color.rgb(7, 17, 22)
        setContent { MaterialTheme(colorScheme = darkColorScheme(
            primary = Mint, background = Ink, surface = Panel,
            onPrimary = Ink, onBackground = Color.White, onSurface = Color.White
        )) { CompassVaultApp(this) } }
    }
}

@Composable
private fun CompassVaultApp(activity: MainActivity) {
    val prefs = remember { activity.getSharedPreferences("compass_vault", Context.MODE_PRIVATE) }
    var hidden by remember {
        mutableStateOf(prefs.getStringSet("hidden_packages", emptySet())?.toSet() ?: emptySet())
    }
    var spacePackages by remember {
        mutableStateOf(prefs.getStringSet("game_space_packages", emptySet())?.toSet() ?: emptySet())
    }
    var screen by remember { mutableStateOf("compass") }
    var taps by remember { mutableIntStateOf(0) }
    var pin by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var isSetup by remember { mutableStateOf(prefs.getString("pin_hash", null) == null) }
    var heading by remember { mutableFloatStateOf(-1f) }
    var sensorAvailable by remember { mutableStateOf(false) }
    var savedBearing by remember { mutableFloatStateOf(prefs.getFloat("vault_bearing", -1f)) }
    var directionEnabled by remember { mutableStateOf(prefs.getBoolean("direction_key_enabled", false)) }
    val tolerance = prefs.getFloat("direction_tolerance", 8f)
    val directionAligned = directionEnabled && savedBearing >= 0f && heading >= 0f &&
        angularDistance(heading, savedBearing) <= tolerance

    DisposableEffect(activity) {
        val manager = activity.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotationSensor = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        sensorAvailable = rotationSensor != null
        val listener = object : SensorEventListener {
            private val rotation = FloatArray(9)
            private val orientation = FloatArray(3)
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                    SensorManager.getRotationMatrixFromVector(rotation, event.values)
                    SensorManager.getOrientation(rotation, orientation)
                    val degrees = Math.toDegrees(orientation[0].toDouble()).toFloat()
                    heading = (degrees + 360f) % 360f
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (rotationSensor != null) manager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { manager.unregisterListener(listener) }
    }

    val apps = remember {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        activity.packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == activity.packageName) null
                else LaunchableApp(info.loadLabel(activity.packageManager).toString(), pkg)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun openVault() {
        isSetup = prefs.getString("pin_hash", null) == null
        pin = ""
        message = ""
        screen = "gate"
    }

    LaunchedEffect(directionAligned, screen) {
        if (directionAligned && screen == "compass") {
            delay(1800)
            if (directionAligned && screen == "compass") openVault()
        }
    }


    Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
        when (screen) {
            "compass" -> Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("COMPASS", color = Mint, fontSize = 13.sp, letterSpacing = 5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("FIELD NAVIGATOR", color = Muted, fontSize = 10.sp, letterSpacing = 3.sp)
                }
                CompassDial(
                    modifier = Modifier.size(290.dp).clickable {
                        if (!directionEnabled) {
                            taps++
                            if (taps >= 7) { taps = 0; openVault() }
                        }
                    },
                    heading = heading
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (heading >= 0f) heading.toInt().toString() + "°" else "--°", color = Mint, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(
                        when {
                            !sensorAvailable -> "Compass sensor unavailable"
                            directionEnabled && directionAligned -> "Direction key recognised"
                            directionEnabled -> "Point toward your saved direction"
                            else -> "Live compass • seven-tap entrance"
                        },
                        color = Muted, fontSize = 12.sp
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Button(onClick = { screen = "space" }, colors = ButtonDefaults.buttonColors(containerColor = Panel)) {
                        Text("OPEN GAME SPACE", color = Mint)
                    }
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = { screen = "drawer" }) { Text("All applications", color = Muted) }
                    TextButton(onClick = { activity.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }) {
                        Text("Set as default Home app", color = Muted)
                    }
                }
            }
            "drawer" -> Column(Modifier.fillMaxSize().padding(20.dp)) {
                Text("Applications", color = Mint, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Apps hidden in Compass Vault won't appear in this drawer.", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                LazyColumn(Modifier.weight(1f)) {
                    items(apps.filterNot { it.packageName in hidden }) { app ->
                        Row(Modifier.fillMaxWidth().clickable {
                            activity.packageManager.getLaunchIntentForPackage(app.packageName)?.let(activity::startActivity)
                        }.padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(app.label, color = Color.White, modifier = Modifier.weight(1f))
                            Text("OPEN", color = Mint, fontSize = 11.sp)
                        }
                        HorizontalDivider(color = Panel)
                    }
                }
                TextButton(onClick = { screen = "compass" }) { Text("Back to compass", color = Mint) }
            }
            "space" -> Column(Modifier.fillMaxSize().padding(20.dp)) {
                Text("Game Space", color = Mint, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("Launch games and any other apps you choose from one place.", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Your apps", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("${spacePackages.size} added", color = Muted, fontSize = 11.sp)
                    }
                    Button(onClick = { screen = "space_add" }) { Text("ADD APPS") }
                }
                Spacer(Modifier.height(8.dp))
                if (spacePackages.isEmpty()) {
                    Text("Your Game Space is empty. Add games or other installed apps to get started.", color = Muted, modifier = Modifier.padding(vertical = 24.dp))
                } else {
                    LazyColumn(Modifier.weight(1f)) {
                        items(apps.filter { it.packageName in spacePackages }) { app ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(app.label, color = Color.White)
                                    Text(if (app.packageName in hidden) "Hidden from this launcher's drawer" else "Ready to launch", color = Muted, fontSize = 10.sp)
                                }
                                TextButton(onClick = {
                                    activity.packageManager.getLaunchIntentForPackage(app.packageName)?.let(activity::startActivity)
                                }) { Text("LAUNCH", color = Mint) }
                                TextButton(onClick = {
                                    spacePackages = spacePackages - app.packageName
                                    prefs.edit().putStringSet("game_space_packages", spacePackages).apply()
                                }) { Text("REMOVE", color = Muted) }
                            }
                            HorizontalDivider(color = Panel)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Performance note", color = Mint, fontWeight = FontWeight.SemiBold)
                Text("Game Space organizes and launches your selected apps. Android still controls background-process scheduling; this version does not forcibly freeze other apps or guarantee higher frame rates.", color = Muted, fontSize = 11.sp)
                TextButton(onClick = { screen = "compass" }) { Text("Back to compass", color = Mint) }
            }
            "space_add" -> Column(Modifier.fillMaxSize().padding(20.dp)) {
                Text("Add apps to Game Space", color = Mint, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("Choose any installed app with a launcher icon, including online and offline games.", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                LazyColumn(Modifier.weight(1f)) {
                    items(apps) { app ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(app.label, color = Color.White)
                                Text(app.packageName, color = Muted, fontSize = 10.sp)
                            }
                            Checkbox(
                                checked = app.packageName in spacePackages,
                                onCheckedChange = { checked ->
                                    spacePackages = if (checked) spacePackages + app.packageName else spacePackages - app.packageName
                                    prefs.edit().putStringSet("game_space_packages", spacePackages).apply()
                                }
                            )
                        }
                        HorizontalDivider(color = Panel)
                    }
                }
                TextButton(onClick = { screen = "space" }) { Text("Done", color = Mint) }
            }
            "gate" -> Column(
                Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(if (isSetup) "Create your vault PIN" else "Vault access", color = Mint, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(if (isSetup) "Choose a PIN with at least 6 digits." else "Enter your PIN to manage hidden apps.", color = Muted)
                Spacer(Modifier.height(24.dp))
                OutlinedTextField(
                    value = pin, onValueChange = { if (it.length <= 12 && it.all(Char::isDigit)) pin = it },
                    label = { Text("PIN") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                )
                if (message.isNotBlank()) Text(message, color = Color(0xFFFF9A8B), modifier = Modifier.padding(8.dp))
                Spacer(Modifier.height(16.dp))
                Button(onClick = {
                    if (isSetup) {
                        if (pin.length < 6) message = "PIN must contain at least 6 digits."
                        else {
                            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
                            prefs.edit().putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                                .putString("pin_hash", hashPin(pin, salt)).apply()
                            isSetup = false; pin = ""; screen = "manage"
                        }
                    } else {
                        val salt = Base64.decode(prefs.getString("pin_salt", ""), Base64.NO_WRAP)
                        val expected = prefs.getString("pin_hash", "") ?: ""
                        if (MessageDigest.isEqual(hashPin(pin, salt).toByteArray(), expected.toByteArray())) {
                            pin = ""; screen = "manage"
                        } else { pin = ""; message = "Incorrect PIN." }
                    }
                }) { Text(if (isSetup) "CREATE PIN" else "UNLOCK VAULT") }
                TextButton(onClick = { pin = ""; screen = "compass" }) { Text("Cancel", color = Muted) }
            }
            "manage" -> Column(Modifier.fillMaxSize().padding(20.dp)) {
                Text("Hidden applications", color = Mint, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("Select apps to remove from this launcher's drawer.", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Directional vault key", color = Color.White)
                        Text(
                            if (savedBearing >= 0f) "Saved: " + savedBearing.toInt() + "° • tolerance ±" + tolerance.toInt() + "°"
                            else "No direction recorded yet",
                            color = Muted, fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = directionEnabled,
                        onCheckedChange = { enabled ->
                            directionEnabled = enabled && savedBearing >= 0f
                            prefs.edit().putBoolean("direction_key_enabled", directionEnabled).apply()
                        }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        if (heading >= 0f) {
                            savedBearing = heading
                            directionEnabled = true
                            prefs.edit().putFloat("vault_bearing", heading).putBoolean("direction_key_enabled", true).apply()
                            message = "Direction saved at " + heading.toInt() + "°."
                        } else message = "No compass sensor reading available."
                    }) { Text("Record this direction") }
                    OutlinedButton(onClick = {
                        savedBearing = -1f
                        directionEnabled = false
                        prefs.edit().remove("vault_bearing").putBoolean("direction_key_enabled", false).apply()
                        message = "Directional key cleared."
                    }) { Text("Clear key") }
                }
                Text("Current heading: " + (if (heading >= 0f) heading.toInt().toString() + "°" else "unavailable"), color = Muted, fontSize = 11.sp)
                if (message.isNotBlank()) Text(message, color = Mint, fontSize = 11.sp)
                Spacer(Modifier.height(12.dp))
                LazyColumn(Modifier.weight(1f)) {
                    items(apps) { app ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(app.label, color = Color.White)
                                Text(app.packageName, color = Muted, fontSize = 10.sp)
                            }
                            Checkbox(
                                checked = app.packageName in hidden,
                                onCheckedChange = { checked ->
                                    hidden = if (checked) hidden + app.packageName else hidden - app.packageName
                                    prefs.edit().putStringSet("hidden_packages", hidden).apply()
                                }
                            )
                        }
                        HorizontalDivider(color = Panel)
                    }
                }
                TextButton(onClick = { screen = "compass" }) { Text("Lock and return to compass", color = Mint) }
            }
        }
    }
}

private fun hashPin(pin: String, salt: ByteArray): String {
    val spec = PBEKeySpec(pin.toCharArray(), salt, 160_000, 256)
    val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    spec.clearPassword()
    return Base64.encodeToString(bytes, Base64.NO_WRAP)
}

private fun angularDistance(a: Float, b: Float): Float {
    val difference = kotlin.math.abs((a - b) % 360f)
    return kotlin.math.min(difference, 360f - difference)
}

@Composable
private fun CompassDial(modifier: Modifier = Modifier, heading: Float = 0f) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension * .46f
            rotate(-if (heading >= 0f) heading else 0f, pivot = c) {
            drawCircle(color = Mint.copy(alpha = .75f), radius = radius, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
            drawCircle(color = Panel, radius = radius * .86f, center = c)
            for (i in 0 until 60) {
                val angle = Math.PI * i / 30.0
                val outer = radius * .96f
                val inner = if (i % 5 == 0) radius * .82f else radius * .90f
                val start = Offset(c.x + kotlin.math.sin(angle).toFloat() * inner, c.y - kotlin.math.cos(angle).toFloat() * inner)
                val end = Offset(c.x + kotlin.math.sin(angle).toFloat() * outer, c.y - kotlin.math.cos(angle).toFloat() * outer)
                drawLine(if (i % 5 == 0) Mint else Muted.copy(alpha = .5f), start, end, strokeWidth = if (i % 5 == 0) 2.dp.toPx() else 1.dp.toPx(), cap = StrokeCap.Round)
            }
            }
            val north = Offset(c.x, c.y - radius * .67f)
            val south = Offset(c.x, c.y + radius * .67f)
            drawLine(Mint, c, north, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
            drawLine(Color.White.copy(alpha = .7f), c, south, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(Mint, radius = 7.dp.toPx(), center = c)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("N", color = Mint, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(100.dp))
            Text("S", color = Muted, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}

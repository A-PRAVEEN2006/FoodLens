package com.example.foodlens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import android.util.Base64
import android.graphics.BitmapFactory
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Sync
import androidx.compose.ui.platform.LocalContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: MainViewModel, 
    historyList: List<HistoryItem>,
    onHistoryClick: (HistoryItem) -> Unit,
    onScanClick: () -> Unit
) {
    val userName by viewModel.userName.collectAsState()
    val avatarBase64 by viewModel.userAvatarBase64.collectAsState()
    val weight by viewModel.weightKg.collectAsState()
    val height by viewModel.heightCm.collectAsState()
    
    val learningProgress by viewModel.learningProgress.collectAsState()
    val isPersonalized by viewModel.isPersonalized.collectAsState()
    val isLearningActive by viewModel.isLearningActive.collectAsState()
    val context = LocalContext.current
    
    val bmi = if (height > 0) weight / ((height / 100f) * (height / 100f)) else 0f
    val bmiCategory = when {
        bmi == 0f -> "N/A"
        bmi < 18.5f -> "Underweight"
        bmi < 25f -> "Normal"
        bmi < 30f -> "Overweight"
        else -> "Obese"
    }

    var showNameDialog by remember { mutableStateOf(false) }
    var inputName by remember { mutableStateOf("") }
    var showBmiDialog by remember { mutableStateOf(false) }
    var inputWeight by remember { mutableStateOf(if (weight > 0) weight.toString() else "") }
    var inputHeight by remember { mutableStateOf(if (height > 0) height.toString() else "") }

    val scanLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = com.journeyapps.barcodescanner.ScanContract()
    ) { result ->
        if (result.contents != null) {
            viewModel.fetchBarcodeNutrition(result.contents)
        }
    }

    // Intercept blank username 
    LaunchedEffect(userName) {
        if (userName.isBlank()) {
            showNameDialog = true
        }
    }

    if (showNameDialog) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Welcome to FoodLens", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Enter your name to personalize your health dashboard:")
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = inputName,
                        onValueChange = { inputName = it },
                        label = { Text("Name") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (inputName.isNotBlank()) {
                        viewModel.saveUserName(inputName.trim())
                        showNameDialog = false
                    }
                }) { Text("Save") }
            }
        )
    }

    if (showBmiDialog) {
        AlertDialog(
            onDismissRequest = { showBmiDialog = false },
            title = { Text("Update Metrics", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    OutlinedTextField(inputWeight, { inputWeight = it }, label = { Text("Weight (kg)") })
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(inputHeight, { inputHeight = it }, label = { Text("Height (cm)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveProfileMetrics(inputWeight.toFloatOrNull() ?: 70f, inputHeight.toFloatOrNull() ?: 170f)
                    showBmiDialog = false
                }) { Text("Update") }
            }
        )
    }

    val displayName = if (userName.isNotBlank()) userName else "User"
    val avatarChar = displayName.take(1).uppercase()
    val todayStats by viewModel.todayStats.collectAsState()
    val todayCals = todayStats.calories
    val todayProtein = todayStats.protein
    val todayCarbs = todayStats.carbs
    val todayFats = todayStats.fats
    val todayFiber = todayStats.fiber

    val dailyCalorieGoal = 2000f
    val calsProgress = (todayCals / dailyCalorieGoal).coerceIn(0f, 1f)

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Header
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp).clickable { showBmiDialog = true }, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("DAILY HUB", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PremiumPurple, letterSpacing = 2.sp)
                    Text("Hello, $displayName!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = Color.White)
                }
                Box(modifier = Modifier.size(50.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                    if (avatarBase64.isNotBlank()) {
                        val bytes = Base64.decode(avatarBase64, Base64.DEFAULT)
                        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bitmap != null) Image(bitmap = bitmap.asImageBitmap(), "Profile", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        Text(avatarChar, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 20.sp)
                    }
                }
            }

            // Ring
            GlassBox(modifier = Modifier.fillMaxWidth().height(260.dp)) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${todayCals.toInt()}", fontSize = 48.sp, fontWeight = FontWeight.Black, color = Color.White)
                        Text("kcal consumed", fontSize = 14.sp, color = Color.White.copy(alpha = 0.6f))
                        Text("${(dailyCalorieGoal - todayCals).toInt().coerceAtLeast(0)} kcal left", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PremiumTeal)
                    }
                    Canvas(modifier = Modifier.size(200.dp)) {
                        drawArc(Color.White.copy(alpha = 0.1f), 135f, 270f, false, style = androidx.compose.ui.graphics.drawscope.Stroke(16.dp.toPx(), cap = StrokeCap.Round))
                        drawArc(brush = Brush.linearGradient(listOf(PremiumPurple, PremiumTeal)), 135f, 270f * calsProgress, false, style = androidx.compose.ui.graphics.drawscope.Stroke(16.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Main Stats
            GlassBox(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("DAILY MACRO BREAKDOWN", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    MacroProgressRow("Protein", todayProtein, 60f, "g", Color(0xFFEF5350))
                    Spacer(modifier = Modifier.height(12.dp))
                    MacroProgressRow("Carbs", todayCarbs, 250f, "g", Color(0xFF66BB6A))
                    Spacer(modifier = Modifier.height(12.dp))
                    MacroProgressRow("Fats", todayFats, 70f, "g", Color(0xFFFFA726))
                    Spacer(modifier = Modifier.height(12.dp))
                    MacroProgressRow("Fiber", todayFiber, 30f, "g", Color(0xFFAB47BC))
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            
            // Animated Body Type
            GlassBox(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("BMI ANALYSIS", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.6f))
                        Text(bmiCategory, fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color.White)
                    }
                    AnimatedBodyType(bmiCategory)
                }
            }
            


            Spacer(modifier = Modifier.height(100.dp))
        }

        ExtendedFloatingActionButton(
            onClick = { 
                viewModel.setPendingCameraLaunch(true)
                onScanClick() 
            },
            modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp),
            containerColor = PremiumPurple,
            contentColor = Color.White,
            shape = RoundedCornerShape(20.dp)
        ) {
            Icon(Icons.Default.PhotoCamera, null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("SCAN NOW", fontWeight = FontWeight.Black)
        }
    }
}

@Composable
fun MacroProgressRow(label: String, value: Float, goal: Float, unit: String, color: Color) {
    val progress = (value / goal).coerceIn(0f, 1f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text("${value.toInt()} / ${goal.toInt()} $unit", fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f))
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                color = color,
                trackColor = Color.White.copy(alpha = 0.1f)
            )
        }
    }
}

@Composable
fun AnimatedBodyType(category: String) {
    val infiniteTransition = rememberInfiniteTransition(label = "body")
    val animScale by infiniteTransition.animateFloat(0.95f, 1.05f, infiniteRepeatable(tween(800, easing = EaseInOutSine), RepeatMode.Reverse), label = "s")
    
    val emoji = when(category) {
        "Underweight" -> "🏃"
        "Normal" -> "🧍"
        "Overweight", "Obese" -> "🏋️"
        else -> "👤"
    }

    Text(emoji, fontSize = 48.sp, modifier = Modifier.graphicsLayer { scaleX = animScale; scaleY = animScale })
}

@Composable
fun NeuralOptimizationCard(
    progress: Int,
    isPersonalized: Boolean,
    isLearningActive: Boolean,
    onSyncClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "neuralPath")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    GlassBox(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("NEURAL OPTIMIZATION", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PremiumPurple, letterSpacing = 1.sp)
                    Text(
                        if (isPersonalized) "Knowledge Overdrive: Active" else "Hybrid Sync: Learning",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                }
                
                // Pulsing Brain Icon
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .graphicsLayer { 
                            alpha = if (isLearningActive) pulseAlpha else 1f
                            scaleX = if (isLearningActive) 1.1f else 1f
                            scaleY = if (isLearningActive) 1.1f else 1f
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Psychology, 
                        contentDescription = null, 
                        tint = if (isPersonalized) PremiumTeal else Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            
            // Learning Depth
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Learning Depth", fontSize = 13.sp, color = Color.White.copy(alpha = 0.7f))
                Text("$progress / 100 samples", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color = if (isPersonalized) PremiumTeal else PremiumPurple,
                trackColor = Color.White.copy(alpha = 0.1f)
            )

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = onSyncClick,
                enabled = !isLearningActive,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White.copy(alpha = 0.1f),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isLearningActive) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SYNCHRONIZING...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("FORCE NEURAL SYNC", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

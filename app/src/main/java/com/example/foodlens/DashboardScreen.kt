package com.example.foodlens

import androidx.compose.foundation.background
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: MainViewModel, 
    historyList: List<HistoryItem>,
    onHistoryClick: (HistoryItem) -> Unit
) {
    val userName by viewModel.userName.collectAsState()
    val avatarBase64 by viewModel.userAvatarBase64.collectAsState()
    val weight by viewModel.weightKg.collectAsState()
    val height by viewModel.heightCm.collectAsState()
    val waterIntake by viewModel.waterIntake.collectAsState()
    val stepsCount by viewModel.stepsCount.collectAsState()
    val nutritionState by viewModel.nutritionState.collectAsState()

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

    // Daily Reset Logic for Trackers
    LaunchedEffect(Unit) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val lastReset = viewModel.sharedPrefs?.getString("last_reset_date", "")
        if (lastReset != today) {
            viewModel.updateWaterIntake(-99) // Reset to 0
            viewModel.resetDailySteps()
            viewModel.sharedPrefs?.edit()?.putString("last_reset_date", today)?.apply()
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
            onDismissRequest = { /* Force user input */ },
            title = { Text("Welcome to FoodLens", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Please enter your name to quickly personalize your health dashboard:")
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
                Button(
                    onClick = {
                        if (inputName.isNotBlank()) {
                            viewModel.saveUserName(inputName.trim())
                            showNameDialog = false
                        }
                    }
                ) { Text("Save") }
            }
        )
    }

    if (showBmiDialog) {
        AlertDialog(
            onDismissRequest = { showBmiDialog = false },
            title = { Text("Biological Profile", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Enter your exact measurements to calculate your BMI natively:")
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = inputWeight,
                        onValueChange = { inputWeight = it },
                        label = { Text("Weight (kg)") },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = inputHeight,
                        onValueChange = { inputHeight = it },
                        label = { Text("Height (cm)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveProfileMetrics(
                            inputWeight.toFloatOrNull() ?: 70f,
                            inputHeight.toFloatOrNull() ?: 170f
                        )
                        showBmiDialog = false
                    }
                ) { Text("Save & Calculate") }
            },
            dismissButton = {
                TextButton(onClick = { showBmiDialog = false }) { Text("Cancel") }
            }
        )
    }

    val displayName = if (userName.isNotBlank()) userName else "User"
    val avatarChar = displayName.take(1).uppercase()

    // Analytics Parsing Logic for "Today"
    val todayFormatter = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    val todayStr = todayFormatter.format(Date())
    
    var todayCals = 0f
    var todayProtein = 0f

    val todayItems = historyList.filter { it.dateString.startsWith(todayStr) }
    todayItems.forEach { item ->
        val lines = item.nutritionText.split("\n")
        var foundTotal = false
        lines.forEach { line ->
            val lower = line.lowercase()
            if (lower.contains("|") && lower.contains("total")) {
                val cells = line.split("|").map { it.trim().removeSurrounding("**") }
                // Table: | empty | Item | Amount | Calories | Protein | Carbs | Fat | Fiber |
                // Indices: 0       1      2        3          4         5       6     7
                if (cells.size >= 5) {
                    val calVal = Regex("\\d+").find(cells[3])?.value?.toFloatOrNull() ?: 0f
                    val protVal = Regex("\\d+").find(cells[4])?.value?.toFloatOrNull() ?: 0f
                    if (calVal > 0f || protVal > 0f) {
                        todayCals += calVal
                        todayProtein += protVal
                        foundTotal = true
                    }
                }
            }
        }
        if (!foundTotal) {
            // Fallback: sum all numbers in columns 3 and 4 for rows that look like data
            lines.drop(2).forEach { line ->
                if (line.contains("|") && !line.lowercase().contains("nutrient") && !line.lowercase().contains("---")) {
                    val cells = line.split("|").map { it.trim().removeSurrounding("**") }
                    if (cells.size >= 5) {
                        val calVal = Regex("\\d+").find(cells[3])?.value?.toFloatOrNull() ?: 0f
                        val protVal = Regex("\\d+").find(cells[4])?.value?.toFloatOrNull() ?: 0f
                        todayCals += calVal
                        todayProtein += protVal
                    }
                }
            }
        }
    }

    val dailyCalorieGoal = 2000f
    val dailyProteinGoal = 60f
    val caloriesLeft = (dailyCalorieGoal - todayCals).coerceAtLeast(0f)
    val calsProgress = (todayCals / dailyCalorieGoal).coerceIn(0f, 1f)
    val proteinProgress = (todayProtein / dailyProteinGoal).coerceIn(0f, 1f)

    // Dynamic Chart Parsing (Last 7 days math engine)
    val weekData = FloatArray(7) { 0f }
    val daysLabel = mutableListOf<String>()
    
    val shortDayFmt = SimpleDateFormat("EEE", Locale.getDefault())
    val calendar = Calendar.getInstance()
    
    for (i in 6 downTo 0) {
        val calClone = calendar.clone() as Calendar
        calClone.add(Calendar.DAY_OF_YEAR, -i)
        val dayKey = todayFormatter.format(calClone.time)
        val shortName = shortDayFmt.format(calClone.time).take(1).uppercase()
        daysLabel.add(shortName)

        val itemsForDay = historyList.filter { it.dateString.startsWith(dayKey) }
        var dayCals = 0f
        itemsForDay.forEach { item ->
            val lines = item.nutritionText.split("\n")
            val totalLine = lines.find { it.lowercase().contains("**total**") || it.lowercase().contains("| total |") }
            if (totalLine != null) {
                val cells = totalLine.split("|").map { it.trim() }
                if (cells.size >= 4) {
                    dayCals += Regex("\\d+").find(cells[3])?.value?.toFloatOrNull() ?: 0f
                }
            }
        }
        weekData[6 - i] = dayCals
    }
    val targetChartMax = 2000f
    // Prevent zero division sizes using a precise visual boundary
    val mappedRatios = weekData.map { 
        if (it <= 0f) 0.02f else (it / targetChartMax).coerceIn(0.15f, 1f) 
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFFEDE7F6), Color.White, Color.White)))
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
        // 1. Premium Header (Tappable for Profile)
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)
                .clickable { showBmiDialog = true }, 
            horizontalArrangement = Arrangement.SpaceBetween, 
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("DAILY HUB", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PremiumPurple, letterSpacing = 2.sp)
                Text("Hello, $displayName!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
            }
            Box(modifier = Modifier.size(50.dp).clip(CircleShape).background(PremiumPurple.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                if (avatarBase64.isNotBlank()) {
                    val bytes = Base64.decode(avatarBase64, Base64.DEFAULT)
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bitmap != null) Image(bitmap = bitmap.asImageBitmap(), "Profile", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Text(avatarChar, fontWeight = FontWeight.Bold, color = PremiumPurple, fontSize = 20.sp)
                }
            }
        }

        // 2. HERO: Animated Progress Ring
        GlassCard(modifier = Modifier.fillMaxWidth().height(260.dp)) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${todayCals.toInt()}", fontSize = 48.sp, fontWeight = FontWeight.Black, color = PremiumPurple)
                    Text("kcal consumed", fontSize = 14.sp, color = Color.Gray)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("${caloriesLeft.toInt()} kcal left", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF00BFA5))
                }
                
                Canvas(modifier = Modifier.size(200.dp)) {
                    drawArc(
                        color = Color(0xFFEEEEEE),
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.sweepGradient(listOf(Color(0xFF7E57C2), Color(0xFF00BFA5), Color(0xFF7E57C2))),
                        startAngle = 135f,
                        sweepAngle = 270f * calsProgress,
                        useCenter = false,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 3. Quick Stats (Interactive Glass Cards)
        Row(modifier = Modifier.fillMaxWidth()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("👣", fontSize = 24.sp)
                            Text("STEPS COUNTER", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray, letterSpacing = 1.sp)
                        }
                        Text("$stepsCount", fontSize = 28.sp, fontWeight = FontWeight.Black, color = PremiumTeal)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Automatic Sensor Sync", fontSize = 12.sp, color = PremiumTeal, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 4. Macro Progress Bar View
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("PROTEIN TARGET", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray, letterSpacing = 1.sp)
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LinearProgressIndicator(
                        progress = { proteinProgress },
                        modifier = Modifier.weight(1f).height(12.dp).clip(CircleShape),
                        color = Color(0xFF00BFA5),
                        trackColor = Color(0xFFEEEEEE)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("${todayProtein.toInt()}g", fontWeight = FontWeight.Bold, color = Color(0xFF00BFA5))
                }
                Text("Goal: ${dailyProteinGoal.toInt()}g", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(top = 4.dp))
            }
        }

            Spacer(modifier = Modifier.height(48.dp))
        }

        ExtendedFloatingActionButton(
            onClick = { scanLauncher.launch(com.journeyapps.barcodescanner.ScanOptions()) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp),
            containerColor = PremiumPurple,
            contentColor = Color.White,
            shape = RoundedCornerShape(20.dp),
            elevation = FloatingActionButtonDefaults.elevation(8.dp)
        ) {
            Icon(Icons.Default.Search, "Scan")
            Spacer(modifier = Modifier.width(8.dp))
            Text("SCAN NOW", fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 1.sp)
        }
    }
}

@Composable
fun AnimatedBodyType(category: String) {
    val infiniteTransition = rememberInfiniteTransition(label = "body_anim")
    
    val emoji: String
    val animScale: State<Float>
    val animTranslationY: State<Float>

    when (category) {
        "Underweight" -> {
            emoji = "🏃" // Fast pulse running
            animScale = infiniteTransition.animateFloat(
                initialValue = 0.9f, targetValue = 1.15f,
                animationSpec = infiniteRepeatable(tween(350, easing = LinearEasing), RepeatMode.Reverse), label = "scale"
            )
            animTranslationY = infiniteTransition.animateFloat(
                initialValue = -8f, targetValue = 4f,
                animationSpec = infiniteRepeatable(tween(250, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "transY"
            )
        }
        "Normal" -> {
            emoji = "🧍" // Smooth floating
            animScale = infiniteTransition.animateFloat(
                initialValue = 0.96f, targetValue = 1.04f,
                animationSpec = infiniteRepeatable(tween(1400, easing = EaseInOutSine), RepeatMode.Reverse), label = "scale"
            )
            animTranslationY = infiniteTransition.animateFloat(
                initialValue = -12f, targetValue = 12f,
                animationSpec = infiniteRepeatable(tween(1600, easing = EaseInOutSine), RepeatMode.Reverse), label = "transY"
            )
        }
        "Overweight", "Obese" -> {
            emoji = "🏋️" // Slow heavy bounce
            animScale = infiniteTransition.animateFloat(
                initialValue = 0.95f, targetValue = 1.06f,
                animationSpec = infiniteRepeatable(tween(650, easing = EaseOutBounce), RepeatMode.Reverse), label = "scale"
            )
            animTranslationY = infiniteTransition.animateFloat(
                initialValue = 0f, targetValue = 16f,
                animationSpec = infiniteRepeatable(tween(850, easing = FastOutLinearInEasing), RepeatMode.Reverse), label = "transY"
            )
        }
        else -> {
            emoji = "👤"
            animScale = remember { mutableStateOf(1f) }
            animTranslationY = remember { mutableStateOf(0f) }
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(
            text = emoji,
            fontSize = 44.sp,
            modifier = Modifier.graphicsLayer {
                scaleX = animScale.value
                scaleY = animScale.value
                translationY = animTranslationY.value
            }
        )
        Spacer(modifier = Modifier.height(8.dp))
        val label = when(category) {
            "Underweight" -> "Slim"
            "Normal" -> "Average"
            "Overweight", "Obese" -> "Fatty"
            else -> "Set"
        }
        Text(label, fontWeight = FontWeight.ExtraBold, color = SoftBlue, fontSize = 13.sp)
    }
}

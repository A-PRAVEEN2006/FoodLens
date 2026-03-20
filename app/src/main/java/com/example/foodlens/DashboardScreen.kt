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
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import android.graphics.BitmapFactory
import android.util.Base64

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(viewModel: MainViewModel, historyList: List<NutritionHistoryItem>) {
    val userName by viewModel.userName.collectAsState()
    val avatarBase64 by viewModel.userAvatarBase64.collectAsState()
    val weight by viewModel.weightKg.collectAsState()
    val height by viewModel.heightCm.collectAsState()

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
        lines.forEach { line ->
            val lower = line.lowercase()
            if (lower.contains("|")) {
                val cellText = line.split("|").filter { it.isNotBlank() }.lastOrNull() ?: ""
                val num = Regex("\\d+(?:\\.\\d+)?").findAll(cellText).mapNotNull { it.value.toFloatOrNull() }.lastOrNull() ?: 0f
                if (lower.contains("calories")) todayCals += num
                else if (lower.contains("protein")) todayProtein += num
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
            lines.forEach { line ->
                if (line.lowercase().contains("|") && line.lowercase().contains("calories")) {
                    val cellText = line.split("|").filter { it.isNotBlank() }.lastOrNull() ?: ""
                    dayCals += Regex("\\d+(?:\\.\\d+)?").findAll(cellText).mapNotNull { it.value.toFloatOrNull() }.lastOrNull() ?: 0f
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .padding(top = 16.dp, start = 16.dp, end = 16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // 1. Top App Bar (Header)
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp, top = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(50.dp).clip(CircleShape).background(SoftBlue.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (avatarBase64.isNotBlank()) {
                        val bytes = Base64.decode(avatarBase64, Base64.DEFAULT)
                        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "Profile",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    } else {
                        Text(avatarChar, fontWeight = FontWeight.ExtraBold, color = SoftBlue, fontSize = 20.sp)
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text("Hello,", color = Color.Gray, fontSize = 14.sp)
                    Text(displayName, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(SoftGreen.copy(alpha = 0.15f))
                        .clickable { 
                            val options = com.journeyapps.barcodescanner.ScanOptions()
                            options.setPrompt("Scan a retail food barcode")
                            options.setBeepEnabled(true)
                            options.setOrientationLocked(false)
                            scanLauncher.launch(options)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(20.dp)) {
                        val w = size.width
                        val h = size.height
                        val c = SoftGreen
                        drawLine(c, Offset(w*0.1f, h*0.1f), Offset(w*0.1f, h*0.9f), strokeWidth = 5f, cap = StrokeCap.Round)
                        drawLine(c, Offset(w*0.4f, h*0.1f), Offset(w*0.4f, h*0.9f), strokeWidth = 9f, cap = StrokeCap.Round)
                        drawLine(c, Offset(w*0.65f, h*0.1f), Offset(w*0.65f, h*0.9f), strokeWidth = 4f, cap = StrokeCap.Round)
                        drawLine(c, Offset(w*0.9f, h*0.1f), Offset(w*0.9f, h*0.9f), strokeWidth = 7f, cap = StrokeCap.Round)
                        
                        // Horizontal red laser beam intercepting the barcode
                        drawLine(Color.Red.copy(alpha=0.6f), Offset(-4f, h*0.5f), Offset(w+4f, h*0.5f), strokeWidth = 3f, cap = StrokeCap.Round)
                    }
                }
            }
        }

        // 2. Greeting Section
        Text(
            text = "Keep track of\nyour health",
            fontWeight = FontWeight.ExtraBold,
            fontSize = 28.sp,
            lineHeight = 34.sp,
            color = Color.Black,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        // 3. Primary Action Card (Biometric Animations)
        Card(
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            colors = CardDefaults.cardColors(containerColor = SoftBlue.copy(alpha = 0.1f)),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(0.dp)
        ) {
            Row(
                modifier = Modifier.padding(24.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Overall Health (BMI)", fontWeight = FontWeight.SemiBold, color = Color.DarkGray)
                    Text(bmiCategory, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = SoftBlue)
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { 
                            inputWeight = if (weight > 0) weight.toString() else ""
                            inputHeight = if (height > 0) height.toString() else ""
                            showBmiDialog = true 
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SoftBlue),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (bmi > 0) "BMI: %.1f".format(bmi) else "Set Profile")
                    }
                }
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(80.dp)) {
                    AnimatedBodyType(bmiCategory)
                }
            }
        }

        // 4. Activity/Category Filters
        val filters = listOf("Nutrition")
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filters) { filter ->
                val isSelected = filter == "Nutrition" 
                FilterChip(
                    selected = isSelected,
                    onClick = { },
                    label = { Text(filter, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SoftGreen,
                        selectedLabelColor = Color.White
                    ),
                    shape = RoundedCornerShape(16.dp)
                )
            }
        }

        // 5. Informational Summary Cards (Row of 2)
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Protein Card
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = CardGray),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Daily Protein", color = Color.Gray, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("${todayProtein.toInt()}g", fontWeight = FontWeight.Bold, fontSize = 24.sp, color = Color.Black)
                    Spacer(modifier = Modifier.height(16.dp))
                    LinearProgressIndicator(
                        progress = { proteinProgress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = SoftGreen,
                        trackColor = SoftGreen.copy(alpha = 0.2f)
                    )
                }
            }

            // Calories Left Card
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = CardGray),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Calories Left", color = Color.Gray, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("${caloriesLeft.toInt()} kcal", fontWeight = FontWeight.Bold, fontSize = 23.sp, color = Color.Black)
                    Spacer(modifier = Modifier.height(16.dp))
                    LinearProgressIndicator(
                        progress = { 1f - calsProgress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = SoftBlue,
                        trackColor = SoftBlue.copy(alpha = 0.2f)
                    )
                }
            }
        }

        // 6. Charts Section (Weekly Calories Overlook)
        Text("Weekly Calories Overview", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Color.Black, modifier = Modifier.padding(bottom = 16.dp))
        Card(
            modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(160.dp).padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                mappedRatios.forEachIndexed { index, heightRatio ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        if (weekData[index] > 0f) {
                            Text("${weekData[index].toInt()}", fontSize = 10.sp, color = SoftBlue, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        Box(
                            modifier = Modifier
                                .width(24.dp)
                                .fillMaxHeight(heightRatio) // Driven dynamically by 7-day calendar logic
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(if (index == 6) SoftGreen else CardGray) // Highlight today
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(daysLabel[index], color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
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

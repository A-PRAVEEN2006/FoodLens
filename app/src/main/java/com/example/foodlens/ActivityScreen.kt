package com.example.foodlens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.foodlens.MainViewModel
import com.example.foodlens.HistoryItem
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.Canvas

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(viewModel: MainViewModel, onHistoryClick: (HistoryItem) -> Unit) {
    val historyList by viewModel.historyList.collectAsState()
    val itemToDelete = remember { mutableStateOf<HistoryItem?>(null) }

    val todayStart = remember {
        java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val todayStr = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date())
    val todayItems = historyList.filter { 
        it.timestamp >= todayStart || (it.timestamp == 0L && it.dateString.contains(todayStr))
    }

    // Aggregate daily stats with bulletproof parsing
    var totalTodayCals = 0
    var totalTodayP = 0f
    var totalTodayC = 0f
    var totalTodayF = 0f
    var totalTodayFiber = 0f

    todayItems.forEach { item ->
        val lines = item.nutritionText.split("\n")
        val multMatch = Regex("(\\d+)x").find(item.nutritionText.lowercase())
        val mult = multMatch?.groupValues?.get(1)?.toFloatOrNull() ?: 1f

        var foundTotalRow = false
        fun extractNum(s: String?): Float {
            if (s == null) return 0f
            return Regex("([\\d.]+)").find(s)?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
        }

        // --- Strategy A: Wide Table Total Row (Online AI) ---
        lines.forEach { line ->
            if (line.lowercase().contains("total") && line.contains("|")) {
                val cells = line.split("|").map { it.trim().removeSurrounding("**") }
                if (cells.size >= 7) {
                    val offset = if (cells[0].isEmpty()) 1 else 0
                    totalTodayCals += (extractNum(cells.getOrNull(2 + offset)) * mult).toInt()
                    totalTodayP += extractNum(cells.getOrNull(3 + offset)) * mult
                    totalTodayC += extractNum(cells.getOrNull(4 + offset)) * mult
                    totalTodayF += extractNum(cells.getOrNull(5 + offset)) * mult
                    totalTodayFiber += extractNum(cells.getOrNull(6 + offset)) * mult
                    foundTotalRow = true
                }
            }
        }
        
        // --- Strategy B: Vertical Keyword Scanning (Offline List) ---
        if (!foundTotalRow) {
            lines.forEach { line ->
                val l = line.lowercase()
                if (l.contains("|") && !l.contains("---") && !l.contains("nutrient")) {
                    val cells = line.split("|").map { it.trim().removeSurrounding("**") }
                    cells.forEachIndexed { idx, cell ->
                        val cellLower = cell.lowercase()
                        val valueCell = cells.getOrNull(idx + 1) ?: ""
                        val value = extractNum(valueCell)
                        if (value > 0) {
                            when {
                                cellLower.contains("calorie") || cellLower.contains("kcal") -> totalTodayCals += (value * mult).toInt()
                                cellLower == "protein" -> totalTodayP += value * mult
                                cellLower.contains("carb") -> totalTodayC += value * mult
                                cellLower == "fats" || cellLower == "fat" -> totalTodayF += value * mult
                                cellLower == "fiber" -> totalTodayFiber += value * mult
                            }
                        }
                    }
                }
            }
        }
    }

    if (itemToDelete.value != null) {
        AlertDialog(
            onDismissRequest = { itemToDelete.value = null },
            title = { Text("Delete Entry") },
            text = { Text("Are you sure you want to delete this recorded meal?") },
            confirmButton = {
                TextButton(onClick = {
                    itemToDelete.value?.let { viewModel.deleteHistoryItem(it) }
                    itemToDelete.value = null
                }) {
                    Text("Delete", color = Color.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete.value = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text("ACTIVITY", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PremiumPurple, letterSpacing = 2.sp, modifier = Modifier.padding(bottom = 8.dp))
        Text("Your Journey", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = Color.White, modifier = Modifier.padding(bottom = 24.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            // Daily Summary Block
            item {
                GlassBox(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("TODAY'S TOTALS", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f), letterSpacing = 1.sp)
                            Text(todayStr, fontSize = 12.sp, color = PremiumPurple, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                        
                        DailySummaryRow("Calories", totalTodayCals, 2000, "kcal", Color.White)
                        Spacer(modifier = Modifier.height(12.dp))
                        DailySummaryRow("Protein", totalTodayP.toInt(), 60, "g", Color(0xFF00BFA5))
                        Spacer(modifier = Modifier.height(12.dp))
                        DailySummaryRow("Carbs", totalTodayC.toInt(), 250, "g", Color(0xFF66BB6A))
                        Spacer(modifier = Modifier.height(12.dp))
                        DailySummaryRow("Fats", totalTodayF.toInt(), 70, "g", Color(0xFFFFA726))
                        Spacer(modifier = Modifier.height(12.dp))
                        DailySummaryRow("Fiber", totalTodayFiber.toInt(), 30, "g", Color(0xFFAB47BC))
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
                Text("RECENT HISTORY", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White.copy(alpha = 0.4f), letterSpacing = 1.sp, modifier = Modifier.padding(bottom = 12.dp))
            }

            // List Implementation
            if (historyList.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        Text("No food snapshots yet.", color = Color.White.copy(alpha = 0.5f))
                    }
                }
            } else {
                items(items = historyList.reversed(), key = { it.timestamp }) { item ->
                    val foodNameLine = item.nutritionText.split("\n").firstOrNull { it.lowercase().startsWith("food name:") }
                    val foodName = foodNameLine?.substringAfter(":")?.trim()?.removeSurrounding("**")?.removeSurrounding("*") ?: "Mixed Meal"
                    
                    GlassBox(
                        modifier = Modifier.fillMaxWidth().combinedClickable(
                            onClick = { onHistoryClick(item) },
                            onLongClick = { itemToDelete.value = item }
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = foodName, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color.White)
                                    Text(text = item.dateString, fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
                                }
                                Box(modifier = Modifier.background(PremiumPurple.copy(alpha = 0.2f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp)) {
                                    Text(item.mode, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 9.sp)
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            
                            // Robust Snippet Calculation
                            val lines = item.nutritionText.split("\n")
                            val multMatch = Regex("selected (\\d+)x portion").find(item.nutritionText.lowercase())
                            val mult = multMatch?.groupValues?.get(1)?.toFloatOrNull() ?: 1f
                            
                            var snipCals = 0
                            val totalRow = lines.find { it.lowercase().contains("total") && it.contains("|") }
                            if (totalRow != null) {
                                val cells = totalRow.split("|").map { it.trim().removeSurrounding("**") }
                                if (cells.size >= 4) {
                                    snipCals = ((Regex("\\d+").find(cells[3])?.value?.toFloatOrNull() ?: 0f) * mult).toInt()
                                }
                            } else {
                                // Fallback sum
                                var sum = 0f
                                lines.forEach { line ->
                                    if (line.contains("|") && !line.lowercase().contains("nutrient") && !line.lowercase().contains("---") && !line.lowercase().contains("item")) {
                                        val cells = line.split("|").map { it.trim().removeSurrounding("**") }
                                        if (cells.size >= 4) {
                                            sum += (Regex("\\d+").find(cells[3])?.value?.toFloatOrNull() ?: 0f)
                                        }
                                    }
                                }
                                snipCals = (sum * mult).toInt()
                            }
                            
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                MacroSnippet("🔥", "$snipCals kcal")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DailySummaryRow(label: String, value: Int, goal: Int, unit: String, color: Color) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
            Text("$value/$goal $unit", fontSize = 14.sp, color = Color.White.copy(alpha = 0.7f))
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { if (goal > 0) (value.toFloat() / goal.toFloat()).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
            color = color,
            trackColor = color.copy(alpha = 0.2f)
        )
    }
}

@Composable
fun HistoryDetailView(item: HistoryItem) {
    val tableLines = item.nutritionText.split("\n").map { it.trim() }.filter { it.startsWith("|") && !it.contains("---") }

    Column(modifier = Modifier
        .fillMaxWidth()
        .background(DeepIndigo)
        .padding(24.dp)
        .verticalScroll(rememberScrollState())
    ) {
        Text("DETAILED BREAKDOWN", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PremiumPurple, letterSpacing = 2.sp)
        Text(item.dateString, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = Color.White)

        Spacer(modifier = Modifier.height(24.dp))

        GlassBox(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Table Header
                Row(modifier = Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp)).padding(16.dp)) {
                    Text("Nutrient", modifier = Modifier.weight(1.2f), fontWeight = FontWeight.Black, color = Color.White, fontSize = 14.sp)
                    Text("Amount", modifier = Modifier.weight(1f), fontWeight = FontWeight.Black, color = Color.White, fontSize = 14.sp)
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Table Body
                tableLines.forEach { line ->
                    val cells = line.split("|").filter { it.isNotBlank() }.map { it.trim() }
                    if (cells.size >= 2) {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(cells[0], modifier = Modifier.weight(1.2f), color = Color.White.copy(alpha = 0.8f), fontWeight = FontWeight.Medium)
                            val amount = if (cells.size >= 3 && cells.size > 6) cells[2] else cells[1]
                            Text(amount, modifier = Modifier.weight(1f), fontWeight = FontWeight.Black, color = Color.White)
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = 0.1f), modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
        
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White.copy(alpha = 0.1f),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text(
                "Captured in ${item.mode} mode", 
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        Spacer(modifier = Modifier.height(40.dp))
    }
}

@Composable
fun MacroSnippet(emoji: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(emoji, fontSize = 12.sp)
        Spacer(modifier = Modifier.width(2.dp))
        Text(text = text, fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
    }
}

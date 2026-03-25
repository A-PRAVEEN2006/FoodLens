package com.example.foodlens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.foundation.CombinedClickableNode
import androidx.compose.foundation.combinedClickable

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(viewModel: MainViewModel, onHistoryClick: (HistoryItem) -> Unit) {
    val historyList by viewModel.historyList.collectAsState()
    val itemToDelete = remember { mutableStateOf<HistoryItem?>(null) }

    val today = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date())
    val todayItems = historyList.filter { it.dateString.contains(today) }

    // Sum for Summary
    var totalTodayCals = 0
    var totalTodayP = 0f
    var totalTodayC = 0f
    var totalTodayF = 0f

    todayItems.forEach { item ->
        val lines = item.nutritionText.split("\n")
        val totalRow = lines.find { it.lowercase().contains("total") && it.contains("|") }
        if (totalRow != null) {
            val cells = totalRow.split("|").map { it.trim().removeSurrounding("**") }
            if (cells.size >= 7) {
                totalTodayCals += Regex("\\d+").find(cells[3])?.value?.toIntOrNull() ?: 0
                totalTodayP += Regex("\\d+").find(cells[4])?.value?.toFloatOrNull() ?: 0f
                totalTodayC += Regex("\\d+").find(cells[5])?.value?.toFloatOrNull() ?: 0f
                totalTodayF += Regex("\\d+").find(cells[6])?.value?.toFloatOrNull() ?: 0f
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
            .background(Brush.verticalGradient(listOf(Color(0xFFEDE7F6), Color.White, Color.White)))
            .padding(16.dp)
    ) {
        Text("ACTIVITY", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PremiumPurple, letterSpacing = 2.sp, modifier = Modifier.padding(bottom = 8.dp))
        Text("Your Journey", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, modifier = Modifier.padding(bottom = 24.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            // Summary Block
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("TODAY'S TOTALS", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.Gray, letterSpacing = 1.sp)
                            Text(today, fontSize = 12.sp, color = PremiumPurple, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                        
                        DailySummaryRow("Calories", totalTodayCals, 2000, "kcal", PremiumPurple)
                        Spacer(modifier = Modifier.height(12.dp))
                        DailySummaryRow("Protein", totalTodayP.toInt(), 60, "g", Color(0xFF00BFA5))
                        Spacer(modifier = Modifier.height(12.dp))
                        DailySummaryRow("Carbs", totalTodayC.toInt(), 250, "g", Color(0xFF66BB6A))
                        Spacer(modifier = Modifier.height(12.dp))
                        DailySummaryRow("Fats", totalTodayF.toInt(), 70, "g", Color(0xFFFFA726))
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
                Text("RECENT HISTORY", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.Gray, letterSpacing = 1.sp, modifier = Modifier.padding(bottom = 12.dp))
            }

            // List or Empty State
            if (historyList.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        Text("No food snapshots yet.", color = Color.Gray)
                    }
                }
            } else {
                items(items = historyList.reversed(), key = { it.timestamp }) { item ->
                    val foodNameLine = item.nutritionText.split("\n").firstOrNull { it.lowercase().startsWith("food name:") }
                    val foodName = foodNameLine?.substringAfter(":")?.trim()?.removeSurrounding("**")?.removeSurrounding("*") ?: "Mixed Meal"
                    
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().combinedClickable(
                            onClick = { onHistoryClick(item) },
                            onLongClick = { itemToDelete.value = item }
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = foodName, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF1A237E))
                                    Text(text = item.dateString, fontSize = 11.sp, color = Color.Gray)
                                }
                                Box(modifier = Modifier.background(PremiumPurple.copy(alpha = 0.1f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp)) {
                                    Text(item.mode, color = PremiumPurple, fontWeight = FontWeight.Bold, fontSize = 9.sp)
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            // Snippet extraction logic (simplified)
                            val tableLines = item.nutritionText.split("\n").map { it.trim() }.filter { it.startsWith("|") && !it.contains("---") }
                            var cals = "0"; var p = "0g"
                            if (tableLines.size >= 2) {
                                tableLines.forEach { line ->
                                    val cells = line.split("|").filter { it.isNotBlank() }.map { it.trim() }
                                    if (cells.size >= 2) {
                                        val name = cells[0].lowercase()
                                        val amount = if (cells.size >= 3 && cells.size > 6) cells[2] else cells[1]
                                        if (name.contains("total") && cells.size >= 6) { cals = Regex("\\d+").find(cells[2])?.value ?: cals; p = cells[3] }
                                        else { if (name.contains("calories")) cals = Regex("\\d+").find(amount)?.value ?: cals; if (name == "protein") p = amount }
                                    }
                                }
                            } else { cals = Regex("calories:\\s*(\\d+)").find(item.nutritionText.lowercase())?.groupValues?.get(1) ?: "0" }
                            
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                MacroSnippet("🔥", "$cals kcal")
                                MacroSnippet("🥩", p)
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
            Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("$value/$goal $unit", fontSize = 14.sp)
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
        .background(Brush.verticalGradient(listOf(Color(0xFFEDE7F6), Color.White)))
        .padding(24.dp)
        .verticalScroll(rememberScrollState())
    ) {
        Text("DETAILED BREAKDOWN", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PremiumPurple, letterSpacing = 2.sp)
        Text(item.dateString, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)

        Spacer(modifier = Modifier.height(24.dp))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Table Header
                Row(modifier = Modifier.fillMaxWidth().background(PremiumPurple.copy(alpha = 0.1f), RoundedCornerShape(12.dp)).padding(16.dp)) {
                    Text("Nutrient", modifier = Modifier.weight(1.2f), fontWeight = FontWeight.Black, color = Color(0xFF1A237E), fontSize = 14.sp)
                    Text("Amount", modifier = Modifier.weight(1f), fontWeight = FontWeight.Black, color = Color(0xFF1A237E), fontSize = 14.sp)
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Table Body
                tableLines.forEach { line ->
                    val cells = line.split("|").filter { it.isNotBlank() }.map { it.trim() }
                    if (cells.size >= 2) {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(cells[0], modifier = Modifier.weight(1.2f), color = Color.DarkGray, fontWeight = FontWeight.Medium)
                            val amount = if (cells.size >= 3 && cells.size > 6) cells[2] else cells[1]
                            Text(amount, modifier = Modifier.weight(1f), fontWeight = FontWeight.Black, color = PremiumPurple)
                        }
                        HorizontalDivider(color = Color(0xFFEEEEEE), modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
        
        // Mode Tag
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = PremiumPurple.copy(alpha = 0.1f),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text(
                "Captured in ${item.mode} mode", 
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = PremiumPurple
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
        Text(
            text = text, 
            fontSize = 11.sp, 
            color = Color.Gray, 
            maxLines = 1, 
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
}

// PremiumTeal is now defined in MainActivity.kt to avoid conflict

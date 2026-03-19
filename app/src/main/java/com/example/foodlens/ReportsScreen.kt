package com.example.foodlens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun ReportsScreen(viewModel: MainViewModel) {
    val historyList by viewModel.historyList.collectAsState()
    
    var totalCarbs = 0f
    var totalProtein = 0f
    var totalFats = 0f

    historyList.forEach { item ->
        val lines = item.nutritionText.split("\n")
        lines.forEach { line ->
            val lower = line.lowercase()
            if (lower.contains("|")) {
                val match = Regex("(\\d+(?:\\.\\d+)?)\\s*(kcal|g|mg)", RegexOption.IGNORE_CASE).find(line.split("|").filter { it.isNotBlank() }.lastOrNull() ?: "")
                val num = match?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: 0f
                if (lower.contains("protein")) totalProtein += num
                else if (lower.contains("carbohydrates") || lower.contains("carbs")) totalCarbs += num
                else if (lower.contains("fats")) totalFats += num
            }
        }
    }

    val totalMacros = totalCarbs + totalProtein + totalFats

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Dietary Macros Breakdown", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 16.dp, top = 24.dp))
        
        if (totalMacros == 0f) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No dietary data available. Scan meals to aggregate distribution charts.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            val carbsAngle = (totalCarbs / totalMacros) * 360f
            val proteinAngle = (totalProtein / totalMacros) * 360f
            val fatsAngle = (totalFats / totalMacros) * 360f

            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(modifier = Modifier.size(200.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.size(180.dp)) {
                            drawArc(
                                color = Color(0xFF43A047), // Green (Carbs)
                                startAngle = -90f,
                                sweepAngle = carbsAngle,
                                useCenter = true,
                                size = Size(size.width, size.height)
                            )
                            drawArc(
                                color = Color(0xFF1E88E5), // Blue (Protein)
                                startAngle = -90f + carbsAngle,
                                sweepAngle = proteinAngle,
                                useCenter = true,
                                size = Size(size.width, size.height)
                            )
                            drawArc(
                                color = Color(0xFFFDD835), // Yellow (Fats)
                                startAngle = -90f + carbsAngle + proteinAngle,
                                sweepAngle = fatsAngle,
                                useCenter = true,
                                size = Size(size.width, size.height)
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(32.dp))
                    
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        MacroLegend("Carbs", Color(0xFF43A047), totalCarbs.toInt(), totalMacros)
                        MacroLegend("Protein", Color(0xFF1E88E5), totalProtein.toInt(), totalMacros)
                        MacroLegend("Fats", Color(0xFFFDD835), totalFats.toInt(), totalMacros)
                    }
                }
            }
        }
    }
}

@Composable
fun MacroLegend(name: String, color: Color, amount: Int, total: Float) {
    val percent = ((amount / total) * 100).toInt()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(shape = androidx.compose.foundation.shape.CircleShape, color = color, modifier = Modifier.size(16.dp)) {}
        Spacer(modifier = Modifier.height(4.dp))
        Text(name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
        Text("${amount}g ($percent%)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

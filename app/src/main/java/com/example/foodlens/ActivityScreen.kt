package com.example.foodlens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun ActivityScreen(historyList: List<NutritionHistoryItem>) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Activity History", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 16.dp, top = 24.dp))
        
        if (historyList.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No past meals analyzed yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            val groupedHistory = historyList.groupBy { it.dateString.substringBefore(" - ") }
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                groupedHistory.forEach { (date, items) ->
                    item {
                        DailyMacroDashboard(date, items)
                    }
                    items(items) { item ->
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(text = item.dateString, fontWeight = FontWeight.Bold)
                                    Text(text = item.mode, color = MaterialTheme.colorScheme.primary)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                NutritionResultComponent(result = item.nutritionText)
                            }
                        }
                    }
                }
            }
        }
    }
}

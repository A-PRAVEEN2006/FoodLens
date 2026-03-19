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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ActivityScreen(viewModel: MainViewModel) {
    val historyList by viewModel.historyList.collectAsState()
    var itemToDelete by remember { mutableStateOf<NutritionHistoryItem?>(null) }

    if (itemToDelete != null) {
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            title = { Text("Delete Meal", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to permanently delete this nutrition record? Your daily charts will automatically recount instantly.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteHistoryItem(itemToDelete!!)
                        itemToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) { Text("Cancel") }
            }
        )
    }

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
                    items(items = items, key = { it.timestamp }) { item ->
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Box(modifier = Modifier.combinedClickable(
                                onClick = { },
                                onLongClick = { itemToDelete = item }
                            )) {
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
                                    Text("Long press card to delete snippet", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha=0.5f), modifier = Modifier.align(Alignment.End).padding(top = 8.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

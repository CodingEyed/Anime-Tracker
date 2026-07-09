package com.example.animetracker.ui.main

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import com.example.animetracker.data.Anime
import com.example.animetracker.data.AiringDay
import com.example.animetracker.data.DefaultDataRepository
import com.example.animetracker.theme.AnimeTrackerTheme
import com.example.animetracker.theme.MutedText
import com.example.animetracker.theme.DarkBorder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
  onItemClick: (NavKey) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current.applicationContext
  val viewModel: MainScreenViewModel = viewModel {
    MainScreenViewModel(DefaultDataRepository(context))
  }
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  
  var activeTab by remember { mutableStateOf("Today") }
  var showAddDialog by remember { mutableStateOf(false) }
  
  // Storage pickers
  val createDocumentLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json")
  ) { uri ->
    if (uri != null) {
      try {
        val json = viewModel.exportBackup()
        context.contentResolver.openOutputStream(uri)?.use { outputStream ->
          outputStream.write(json.toByteArray())
          outputStream.flush()
        }
        Toast.makeText(context, "Backup exported successfully", Toast.LENGTH_SHORT).show()
      } catch (e: Exception) {
        Toast.makeText(context, "Failed to write backup: ${e.message}", Toast.LENGTH_SHORT).show()
      }
    }
  }

  val openDocumentLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      try {
        context.contentResolver.openInputStream(uri)?.use { inputStream ->
          val json = inputStream.bufferedReader().use { it.readText() }
          viewModel.importBackup(json) { success ->
            if (success) {
              Toast.makeText(context, "Backup imported successfully", Toast.LENGTH_SHORT).show()
            } else {
              Toast.makeText(context, "Invalid backup format", Toast.LENGTH_SHORT).show()
            }
          }
        }
      } catch (e: Exception) {
        Toast.makeText(context, "Failed to read backup: ${e.message}", Toast.LENGTH_SHORT).show()
      }
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            "Anime Tracker",
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge
          )
        },
        actions = {
          IconButton(onClick = { createDocumentLauncher.launch("anime_backup.json") }) {
            Icon(Icons.Default.Share, contentDescription = "Export Backup")
          }
          IconButton(onClick = { openDocumentLauncher.launch(arrayOf("application/json")) }) {
            Icon(Icons.Default.Refresh, contentDescription = "Import Backup")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background
        )
      )
    },
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showAddDialog = true },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = Color.White
      ) {
        Icon(Icons.Default.Add, contentDescription = "Add Anime")
      }
    },
    modifier = modifier.fillMaxSize()
  ) { padding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
    ) {
      // Day Filtering tabs
      DayTabRow(
        selectedTab = activeTab,
        onTabSelected = { activeTab = it }
      )

      Spacer(modifier = Modifier.height(8.dp))

      when (state) {
        MainScreenUiState.Loading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
          }
        }
        is MainScreenUiState.Error -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
              "Error loading data: ${(state as MainScreenUiState.Error).throwable.message}",
              color = MaterialTheme.colorScheme.error
            )
          }
        }
        is MainScreenUiState.Success -> {
          val animeList = (state as MainScreenUiState.Success).data
          val filteredList = filterAnimeList(animeList, activeTab)
          
          if (filteredList.isEmpty()) {
            EmptyStateView(tabName = activeTab)
          } else {
            LazyColumn(
              contentPadding = PaddingValues(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.fillMaxSize()
            ) {
              items(filteredList, key = { it.id }) { anime ->
                AnimeCard(
                  anime = anime,
                  onProgressChange = { newProgress ->
                    viewModel.updateAnimeProgress(anime, newProgress)
                  },
                  onNotificationToggle = { enabled ->
                    viewModel.toggleNotification(anime, enabled)
                  },
                  onDeleteClick = {
                    viewModel.deleteAnime(anime.id)
                  }
                )
              }
            }
          }
        }
      }
    }
  }

  if (showAddDialog) {
    AddAnimeDialog(
      onDismiss = { showAddDialog = false },
      onConfirm = { title, desc, day, time, total, notify, startDate ->
        viewModel.addAnime(title, desc, day, time, total, notify, startDate)
        showAddDialog = false
      }
    )
  }
}

@Composable
fun DayTabRow(
  selectedTab: String,
  onTabSelected: (String) -> Unit
) {
  val tabs = listOf("Today", "All", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
  ScrollableTabRow(
    selectedTabIndex = tabs.indexOf(selectedTab).coerceAtLeast(0),
    edgePadding = 16.dp,
    containerColor = Color.Transparent,
    contentColor = MaterialTheme.colorScheme.primary,
    divider = {},
    indicator = { tabPositions ->
      val index = tabs.indexOf(selectedTab).coerceAtLeast(0)
      if (index < tabPositions.size) {
        TabRowDefaults.SecondaryIndicator(
          modifier = Modifier.tabIndicatorOffset(tabPositions[index]),
          color = MaterialTheme.colorScheme.primary
        )
      }
    }
  ) {
    tabs.forEach { tab ->
      Tab(
        selected = selectedTab == tab,
        onClick = { onTabSelected(tab) },
        text = {
          Text(
            text = tab,
            fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Normal
          )
        }
      )
    }
  }
}

private fun filterAnimeList(list: List<Anime>, tab: String): List<Anime> {
  if (tab == "All") return list
  
  val targetDay = if (tab == "Today") {
    getCurrentDayOfWeek()
  } else {
    when (tab) {
      "Mon" -> AiringDay.MONDAY
      "Tue" -> AiringDay.TUESDAY
      "Wed" -> AiringDay.WEDNESDAY
      "Thu" -> AiringDay.THURSDAY
      "Fri" -> AiringDay.FRIDAY
      "Sat" -> AiringDay.SATURDAY
      "Sun" -> AiringDay.SUNDAY
      else -> AiringDay.MONDAY
    }
  }
  return list.filter { it.airingDay == targetDay }
}

private fun getCurrentDayOfWeek(): AiringDay {
  val day = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
  return when (day) {
    Calendar.MONDAY -> AiringDay.MONDAY
    Calendar.TUESDAY -> AiringDay.TUESDAY
    Calendar.WEDNESDAY -> AiringDay.WEDNESDAY
    Calendar.THURSDAY -> AiringDay.THURSDAY
    Calendar.FRIDAY -> AiringDay.FRIDAY
    Calendar.SATURDAY -> AiringDay.SATURDAY
    Calendar.SUNDAY -> AiringDay.SUNDAY
    else -> AiringDay.MONDAY
  }
}

@Composable
fun EmptyStateView(tabName: String) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .padding(32.dp),
    contentAlignment = Alignment.Center
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Icon(
        Icons.Default.Info,
        contentDescription = "Empty",
        tint = MutedText,
        modifier = Modifier.size(64.dp)
      )
      Spacer(modifier = Modifier.height(16.dp))
      Text(
        text = "No Anime Airing",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
      )
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = if (tabName == "Today") {
          "You have no anime scheduled to air today. Add some or check the other days!"
        } else {
          "No anime tracked for $tabName yet. Tap '+' below to add one!"
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MutedText,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center
      )
    }
  }
}

@Composable
fun AnimeCard(
  anime: Anime,
  onProgressChange: (Int) -> Unit,
  onNotificationToggle: (Boolean) -> Unit,
  onDeleteClick: () -> Unit
) {
  val progress = if (anime.totalEpisodes > 0) {
    anime.watchedEpisodes.toFloat() / anime.totalEpisodes
  } else 0f

  val isFutureStart = remember(anime.startDate) {
    if (anime.startDate.isNullOrEmpty()) false else {
      try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val date = sdf.parse(anime.startDate)
        date != null && date.after(Date())
      } catch (e: Exception) {
        false
      }
    }
  }

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = androidx.compose.foundation.BorderStroke(1.dp, DarkBorder)
  ) {
    Column {
      // Card Gradient Header
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .background(
            Brush.horizontalGradient(
              colors = listOf(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
              )
            )
          )
          .padding(horizontal = 16.dp, vertical = 12.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = anime.title,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = "Airs ${anime.airingDay.name.lowercase().replaceFirstChar { it.uppercase() }} at ${anime.airingTime}",
              style = MaterialTheme.typography.bodySmall,
              color = Color.White.copy(alpha = 0.8f)
            )
          }

          IconButton(
            onClick = onDeleteClick,
            modifier = Modifier.size(36.dp)
          ) {
            Icon(
              Icons.Default.Delete,
              contentDescription = "Delete Anime",
              tint = Color.White.copy(alpha = 0.9f)
            )
          }
        }
      }

      // Card Content
      Column(modifier = Modifier.padding(16.dp)) {
        if (anime.description.isNotEmpty()) {
          Text(
            text = anime.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MutedText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(bottom = 12.dp)
          )
        }

        // Future Start Badge
        if (isFutureStart) {
          Card(
            colors = CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f)
            ),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(bottom = 12.dp)
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
              Icon(
                Icons.Default.Info,
                contentDescription = "Info",
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Reminders start: ${anime.startDate}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
                fontWeight = FontWeight.Bold
              )
            }
          }
        }

        // Episode Progress Slider/Text
        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = "Progress: ${anime.watchedEpisodes} / ${anime.totalEpisodes} episodes",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
          )
          Text(
            text = "${(progress * 100).toInt()}%",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
          )
        }

        Spacer(modifier = Modifier.height(6.dp))

        LinearProgressIndicator(
          progress = { progress },
          modifier = Modifier
            .fillMaxWidth()
            .height(8.dp),
          color = MaterialTheme.colorScheme.primary,
          trackColor = DarkBorder,
          strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Card Control Buttons
        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth()
        ) {
          // Adjust progress buttons
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { onProgressChange(anime.watchedEpisodes - 1) },
              enabled = anime.watchedEpisodes > 0,
              colors = IconButtonDefaults.iconButtonColors(
                containerColor = DarkBorder,
                disabledContainerColor = DarkBorder.copy(alpha = 0.5f)
              ),
              modifier = Modifier.size(36.dp)
            ) {
              Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = "Decrease Progress",
                tint = Color.White
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            IconButton(
              onClick = { onProgressChange(anime.watchedEpisodes + 1) },
              enabled = anime.watchedEpisodes < anime.totalEpisodes,
              colors = IconButtonDefaults.iconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
              ),
              modifier = Modifier.size(36.dp)
            ) {
              Icon(
                Icons.Default.KeyboardArrowUp,
                contentDescription = "Increase Progress",
                tint = Color.White
              )
            }
          }

          // Notification Toggle
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .clickable { onNotificationToggle(!anime.notificationsEnabled) }
              .padding(4.dp)
          ) {
            Icon(
              imageVector = if (anime.notificationsEnabled) Icons.Default.Notifications else Icons.Default.Notifications,
              contentDescription = "Notification Status",
              tint = if (anime.notificationsEnabled) MaterialTheme.colorScheme.secondary else MutedText,
              modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = if (anime.notificationsEnabled) "Reminder On" else "Reminder Off",
              style = MaterialTheme.typography.bodySmall,
              color = if (anime.notificationsEnabled) MaterialTheme.colorScheme.secondary else MutedText,
              fontWeight = FontWeight.Medium
            )
          }
        }
      }
    }
  }
}

@Composable
fun AddAnimeDialog(
  onDismiss: () -> Unit,
  onConfirm: (
    title: String,
    description: String,
    airingDay: AiringDay,
    airingTime: String,
    totalEpisodes: Int,
    notificationsEnabled: Boolean,
    startDate: String?
  ) -> Unit
) {
  var title by remember { mutableStateOf("") }
  var description by remember { mutableStateOf("") }
  var airingDay by remember { mutableStateOf(AiringDay.MONDAY) }
  var airingTime by remember { mutableStateOf("18:00") }
  var totalEpisodes by remember { mutableStateOf("12") }
  var notificationsEnabled by remember { mutableStateOf(true) }
  var startDate by remember { mutableStateOf("") }

  val context = LocalContext.current

  Dialog(onDismissRequest = onDismiss) {
    Card(
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = androidx.compose.foundation.BorderStroke(1.dp, DarkBorder),
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 16.dp)
    ) {
      Column(
        modifier = Modifier
          .padding(24.dp)
          .fillMaxWidth()
      ) {
        Text(
          text = "Track New Anime",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(bottom = 16.dp)
        )

        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Title *") },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          label = { Text("Description") },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Airing Day Select
        Text(
          text = "Airing Day",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(bottom = 4.dp)
        )
        var dayMenuExpanded by remember { mutableStateOf(false) }
        Box(modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(
            onClick = { dayMenuExpanded = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
          ) {
            Text(airingDay.name.lowercase().replaceFirstChar { it.uppercase() })
          }
          DropdownMenu(
            expanded = dayMenuExpanded,
            onDismissRequest = { dayMenuExpanded = false }
          ) {
            AiringDay.values().forEach { day ->
              DropdownMenuItem(
                text = { Text(day.name.lowercase().replaceFirstChar { it.uppercase() }) },
                onClick = {
                  airingDay = day
                  dayMenuExpanded = false
                }
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Airing Time and Start Date
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          // Airing Time
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Airing Time",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(bottom = 4.dp)
            )
            OutlinedButton(
              onClick = {
                val calendar = Calendar.getInstance()
                android.app.TimePickerDialog(
                  context,
                  { _, hour, minute ->
                    airingTime = String.format(Locale.US, "%02d:%02d", hour, minute)
                  },
                  calendar.get(Calendar.HOUR_OF_DAY),
                  calendar.get(Calendar.MINUTE),
                  true
                ).show()
              },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp)
            ) {
              Text(airingTime)
            }
          }

          // Start Date (Optional)
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Start Date (Future)",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(bottom = 4.dp)
            )
            OutlinedButton(
              onClick = {
                val calendar = Calendar.getInstance()
                android.app.DatePickerDialog(
                  context,
                  { _, year, month, day ->
                    startDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day)
                  },
                  calendar.get(Calendar.YEAR),
                  calendar.get(Calendar.MONTH),
                  calendar.get(Calendar.DAY_OF_MONTH)
                ).show()
              },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp)
            ) {
              Text(if (startDate.isEmpty()) "Today" else startDate)
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          OutlinedTextField(
            value = totalEpisodes,
            onValueChange = { totalEpisodes = it },
            label = { Text("Episodes") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp)
          )

          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .weight(1.2f)
              .clickable { notificationsEnabled = !notificationsEnabled }
              .padding(vertical = 8.dp)
          ) {
            Checkbox(
              checked = notificationsEnabled,
              onCheckedChange = { notificationsEnabled = it }
            )
            Text(
              text = "Alert weekly",
              style = MaterialTheme.typography.bodyMedium
            )
          }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Confirm / Cancel
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End
        ) {
          TextButton(onClick = onDismiss) {
            Text("Cancel", color = MutedText)
          }
          Spacer(modifier = Modifier.width(8.dp))
          Button(
            onClick = {
              if (title.isNotBlank()) {
                onConfirm(
                  title.trim(),
                  description.trim(),
                  airingDay,
                  airingTime,
                  totalEpisodes.toIntOrNull() ?: 12,
                  notificationsEnabled,
                  startDate.ifEmpty { null }
                )
              } else {
                Toast.makeText(context, "Title is required", Toast.LENGTH_SHORT).show()
              }
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
          ) {
            Text("Add", color = Color.White)
          }
        }
      }
    }
  }
}

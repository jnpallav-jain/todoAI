package com.todoai.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.todoai.app.model.NearbyPlace
import com.todoai.app.model.TaskRecommendation
import com.todoai.app.model.TodoTask
import com.todoai.app.services.AppContainer
import com.todoai.app.viewmodel.AddTaskViewModel
import com.todoai.app.viewmodel.FreeTimeAssistantViewModel
import com.todoai.app.viewmodel.ProfileViewModel
import com.todoai.app.viewmodel.RecommendationDetailViewModel
import com.todoai.app.viewmodel.TaskListViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoAiApp(container: AppContainer) {
    val session by container.authService.session.collectAsState()

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = androidx.compose.ui.graphics.Color(0xFF2563EB),
            secondary = androidx.compose.ui.graphics.Color(0xFF0F766E),
            tertiary = androidx.compose.ui.graphics.Color(0xFFB45309)
        )
    ) {
        Surface {
            if (session == null) {
                LoginScreen(authService = container.authService)
            } else {
                MainApp(container = container)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainApp(container: AppContainer) {
    val taskListViewModel = remember {
        TaskListViewModel(container.taskRepository, container.calendarService)
    }
    val addTaskViewModel = remember {
        AddTaskViewModel(container.taskRepository)
    }
    val freeTimeViewModel = remember {
        FreeTimeAssistantViewModel(container.taskRepository, container.aiTaskService, container.locationService)
    }
    val detailViewModel = remember {
        RecommendationDetailViewModel(container.nearbyPlacesService, container.locationService)
    }
    val profileViewModel = remember {
        ProfileViewModel(container.taskRepository, container.authService)
    }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedRecommendation by remember { mutableStateOf<TaskRecommendation?>(null) }
    var isAddingTask by rememberSaveable { mutableStateOf(false) }
    var isViewingStatistics by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        taskListViewModel.load()
    }

    if (selectedRecommendation != null) {
        RecommendationDetailScreen(
            recommendation = selectedRecommendation!!,
            viewModel = detailViewModel,
            onBack = { selectedRecommendation = null }
        )
        return
    }

    if (isAddingTask) {
        AddTaskRoute(
            viewModel = addTaskViewModel,
            onBack = {
                isAddingTask = false
                taskListViewModel.load()
            }
        )
        return
    }

    if (isViewingStatistics) {
        StatisticsRoute(
            viewModel = profileViewModel,
            onBack = { isViewingStatistics = false }
        )
        return
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("TodoAI") }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Text("AI") },
                    label = { Text("Free Time") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Text("T") },
                    label = { Text("Tasks") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Text("P") },
                    label = { Text("Profile") }
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { isAddingTask = true }) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = "Add task")
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            0 -> FreeTimeAssistantScreen(freeTimeViewModel, innerPadding) { selectedRecommendation = it }
            1 -> TaskListScreen(taskListViewModel, innerPadding)
            else -> ProfileScreen(profileViewModel, innerPadding) { isViewingStatistics = true }
        }
    }
}

@Composable
private fun LoginScreen(
    authService: com.todoai.app.services.AuthService
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    fun runAuth(block: suspend () -> Unit) {
        scope.launch {
            isLoading = true
            errorMessage = null
            runCatching { block() }.onFailure { e ->
                errorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: "${e::class.simpleName}: (no message)"
            }
            isLoading = false
        }
    }

    val googleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        runAuth { authService.handleGoogleSignInResult(result.data) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("TodoAI", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(32.dp))

        Button(
            onClick = { googleLauncher.launch(authService.googleSignInIntent(context)) },
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (isLoading) "Signing in…" else "Sign in with Google")
        }

        Spacer(Modifier.height(24.dp))
        Text("or", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Email") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true
        )
        Spacer(Modifier.height(16.dp))
        OutlinedButton(
            onClick = { runAuth { authService.signIn(email, password) } },
            enabled = email.isNotBlank() && password.isNotBlank() && !isLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Sign in with email")
        }

        errorMessage?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun TaskListScreen(viewModel: TaskListViewModel, paddingValues: PaddingValues) {
    val state by viewModel.uiState.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.tasks.isEmpty()) {
            item {
                EmptyState(title = "No tasks", body = "Add a task to get started.")
            }
        }

        items(state.tasks, key = { it.id }) { task ->
            TaskCard(
                task = task,
                onComplete = { viewModel.complete(task) },
                onCalendar = { viewModel.addToCalendar(task) },
                onDelete = { viewModel.delete(task) }
            )
        }
    }

    state.errorMessage?.let {
        ErrorDialog(message = it, onDismiss = viewModel::clearError)
    }
}

@Composable
private fun AddTaskScreen(viewModel: AddTaskViewModel, paddingValues: PaddingValues) {
    val state by viewModel.uiState.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OutlinedTextField(
                value = state.taskText,
                onValueChange = viewModel::updateTaskText,
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                label = { Text("Task") }
            )
        }
        item {
            Button(
                onClick = viewModel::saveDirect,
                enabled = state.taskText.isNotBlank() && !state.isLoading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (state.isLoading) "Saving" else "Save")
            }
        }
    }

    state.errorMessage?.let {
        ErrorDialog(message = it, onDismiss = viewModel::clearError)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTaskRoute(
    viewModel: AddTaskViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add Task") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        AddTaskScreen(viewModel = viewModel, paddingValues = innerPadding)
    }
}

@Composable
private fun FreeTimeAssistantScreen(
    viewModel: FreeTimeAssistantViewModel,
    paddingValues: PaddingValues,
    onRecommendationClick: (TaskRecommendation) -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OutlinedTextField(
                value = state.prompt,
                onValueChange = viewModel::updatePrompt,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Ask") },
                placeholder = { Text("I have 1 hour today") }
            )
        }
        item {
            Button(
                onClick = viewModel::ask,
                enabled = !state.isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (state.isLoading) "Checking" else "Find Tasks")
            }
        }

        if (state.recommendations.isNotEmpty()) {
            item {
                Text("Recommendations", style = MaterialTheme.typography.titleMedium)
            }
            items(state.recommendations, key = { it.taskId }) { recommendation ->
                RecommendationCard(recommendation, onClick = { onRecommendationClick(recommendation) })
            }
        }
    }

    state.errorMessage?.let {
        ErrorDialog(message = it, onDismiss = viewModel::clearError)
    }
}

@Composable
private fun ProfileScreen(
    viewModel: ProfileViewModel,
    paddingValues: PaddingValues,
    onStatisticsClick: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var showSignOutDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.load()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(state.displayName, style = MaterialTheme.typography.headlineMedium)
                state.email?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth().clickable { onStatisticsClick() }) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Statistics", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "View active and completed task progress.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth().clickable { showSignOutDialog = true }) {
                Text(
                    "Sign out",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        viewModel.signOut()
                    }
                ) {
                    Text("Sign out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancel")
                }
            },
            title = { Text("Sign out?") },
            text = { Text("Are you sure you want to sign out?") }
        )
    }

    state.errorMessage?.let {
        ErrorDialog(message = it, onDismiss = viewModel::clearError)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatisticsRoute(
    viewModel: ProfileViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var showCompletedTasks by rememberSaveable { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) {
        viewModel.load()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Statistics") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Completed", style = MaterialTheme.typography.titleMedium)
                        Text("${state.completedPercentage}%", style = MaterialTheme.typography.headlineLarge)
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Active tasks", style = MaterialTheme.typography.titleMedium)
                        Text(state.activeTasks.toString(), style = MaterialTheme.typography.headlineMedium)
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth().clickable { showCompletedTasks = true }) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Completed tasks", style = MaterialTheme.typography.titleMedium)
                        Text(state.completedTasks.toString(), style = MaterialTheme.typography.headlineMedium)
                    }
                }
            }
        }
    }

    if (showCompletedTasks) {
        CompletedTasksBottomSheet(
            tasks = state.completedTaskList,
            onDismiss = { showCompletedTasks = false }
        )
    }

    state.errorMessage?.let {
        ErrorDialog(message = it, onDismiss = viewModel::clearError)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompletedTasksBottomSheet(
    tasks: List<TodoTask>,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Completed Tasks", style = MaterialTheme.typography.titleLarge)

            if (tasks.isEmpty()) {
                Text(
                    "No completed tasks yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(tasks, key = { it.id }) { task ->
                        CompletedTaskRow(task)
                    }
                }
            }
        }
    }
}

@Composable
private fun CompletedTaskRow(task: TodoTask) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "Completed ${task.updatedAt.display()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TaskCard(
    task: TodoTask,
    onComplete: () -> Unit,
    onCalendar: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text("Created ${task.createdAt.display()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (task.aiReason.isNotBlank()) {
                    Text(task.aiReason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onComplete) {
                        Text("Done")
                    }
                    OutlinedButton(onClick = onCalendar) {
                        Text("Calendar")
                    }
                }
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Delete task",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun RecommendationCard(recommendation: TaskRecommendation, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable { onClick() }) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(recommendation.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            }
            Text(recommendation.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecommendationDetailScreen(
    recommendation: TaskRecommendation,
    viewModel: RecommendationDetailViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    BackHandler(onBack = onBack)

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.load(recommendation.title)
    }

    LaunchedEffect(recommendation.taskId) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) viewModel.load(recommendation.title)
        else permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(recommendation.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(recommendation.reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                Text(
                    "Nearby Places" + if (state.searchedTag.isNotBlank()) " · searching \"${state.searchedTag}\"" else "",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            when {
                state.isLoading -> item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.places.isEmpty() && !state.isLoading -> item {
                    Text("No nearby places found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> items(state.places, key = { it.name + it.latitude }) { place ->
                    NearbyPlaceCard(place, context)
                }
            }
        }
    }

    state.errorMessage?.let {
        ErrorDialog(message = it, onDismiss = viewModel::clearError)
    }
}

@Composable
private fun NearbyPlaceCard(place: NearbyPlace, context: android.content.Context) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(place.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(
                    if (place.distanceMeters < 1000) "${place.distanceMeters.toInt()} m"
                    else "${"%.1f".format(place.distanceMeters / 1000)} km",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(place.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = {
                    val uri = Uri.parse("geo:${place.latitude},${place.longitude}?q=${Uri.encode(place.name)}")
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Directions")
            }
        }
    }
}

@Composable
private fun EmptyState(title: String, body: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ErrorDialog(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("OK")
            }
        },
        title = { Text("TodoAI") },
        text = { Text(message) }
    )
}

private fun Instant.display(): String =
    DateTimeFormatter.ofPattern("MMM d, h:mm a")
        .withZone(ZoneId.systemDefault())
        .format(this)

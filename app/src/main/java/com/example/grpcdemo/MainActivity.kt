
package com.example.grpcdemo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.grpcdemo.network.GrpcTaskClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RpcEvent(
    val method: String,
    val result: String,
    val success: Boolean
)

class MainActivity : ComponentActivity() {

    private lateinit var client: GrpcTaskClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        client = GrpcTaskClient(
            host = "127.0.0.1",
            port = 50051
        )

        setContent {
            MaterialTheme {
                DashboardScreen(
                    getTasks = {
                        withContext(Dispatchers.IO) {
                            client.getTasks()
                        }
                    },
                    createTask = { title ->
                        withContext(Dispatchers.IO) {
                            client.createTask(title)
                        }
                    },
                    completeTask = { id ->
                        withContext(Dispatchers.IO) {
                            client.completeTask(id)
                        }
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        client.shutdown()
        super.onDestroy()
    }
}

@Composable
fun DashboardScreen(
    getTasks: suspend () -> List<Task>,
    createTask: suspend (String) -> Task,
    completeTask: suspend (Int) -> Task
) {
    var tasks by remember { mutableStateOf(emptyList<Task>()) }
    var title by remember { mutableStateOf("") }

    var connected by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var statusMessage by remember {
        mutableStateOf("Sprawdzanie połączenia...")
    }

    var history by remember {
        mutableStateOf(emptyList<RpcEvent>())
    }

    val scope = rememberCoroutineScope()

    fun runRpc(
        method: String,
        operation: suspend () -> String
    ) {
        if (loading) return

        scope.launch {
            loading = true

            try {
                val result = operation()

                connected = true
                statusMessage = "Serwer odpowiada poprawnie"

                history = listOf(
                    RpcEvent(method, result, true)
                ) + history

                history = history.take(15)

            } catch (e: Exception) {
                connected = false
                statusMessage = e.message ?: "Błąd komunikacji"

                history = listOf(
                    RpcEvent(
                        method,
                        e.message ?: "Nieznany błąd",
                        false
                    )
                ) + history

                history = history.take(15)

            } finally {
                loading = false
            }
        }
    }

    // Automatyczny test połączenia przy uruchomieniu
    LaunchedEffect(Unit) {
        runRpc("GetTasks") {
            val result = getTasks()
            tasks = result

            "Otrzymano ${result.size} zadań"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        // Nagłówek
        Text(
            text = "gRPC Client Dashboard",
            style = MaterialTheme.typography.headlineMedium
        )

        Text(
            text = "Android Client ↔ JVM Backend",
            style = MaterialTheme.typography.bodyMedium
        )

        // Status połączenia
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (connected)
                    MaterialTheme.colorScheme.primaryContainer
                else
                    MaterialTheme.colorScheme.errorContainer
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (connected)
                        "● CONNECTED"
                    else
                        "● DISCONNECTED",
                    style = MaterialTheme.typography.titleMedium
                )

                Text("Backend: 127.0.0.1:50051")
                Text("Transport: gRPC / HTTP/2")
                Text(statusMessage)
            }
        }

        // Operacje RPC
        Text(
            text = "Operacje RPC",
            style = MaterialTheme.typography.titleLarge
        )

        OutlinedButton(
            onClick = {
                runRpc("GetTasks") {
                    val result = getTasks()
                    tasks = result
                    "Otrzymano ${result.size} zadań"
                }
            },
            enabled = !loading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("GetTasks – pobierz dane")
        }

        HorizontalDivider()

        // CreateTask
        Text(
            text = "CreateTask",
            style = MaterialTheme.typography.titleMedium
        )

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Nazwa nowego zadania") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            enabled = !loading
        )

        Button(
            onClick = {
                val taskTitle = title.trim()

                runRpc("CreateTask") {
                    val created = createTask(taskTitle)

                    tasks = tasks + created
                    title = ""

                    "Serwer utworzył zadanie ID=${created.id}"
                }
            },
            enabled = !loading && title.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Wyślij CreateTask")
        }

        HorizontalDivider()

        // Lista zadań
        Text(
            text = "Dane otrzymane z backendu",
            style = MaterialTheme.typography.titleLarge
        )

        if (tasks.isEmpty()) {
            Text("Brak zadań")
        }

        tasks.forEach { task ->
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            "#${task.id} ${task.title}",
                            style = MaterialTheme.typography.bodyLarge
                        )

                        Text(
                            if (task.completed)
                                "Ukończone"
                            else
                                "W trakcie"
                        )
                    }

                    if (!task.completed) {
                        Button(
                            onClick = {
                                runRpc("CompleteTask") {
                                    val updated =
                                        completeTask(task.id)

                                    tasks = tasks.map {
                                        if (it.id == updated.id)
                                            updated
                                        else
                                            it
                                    }

                                    "Serwer ukończył zadanie ID=${updated.id}"
                                }
                            },
                            enabled = !loading
                        ) {
                            Text("Ukończ")
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        // Historia komunikacji
        Text(
            text = "Historia komunikacji RPC",
            style = MaterialTheme.typography.titleLarge
        )

        if (history.isEmpty()) {
            Text("Brak wykonanych operacji")
        }

        history.forEach { event ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (event.success)
                        MaterialTheme.colorScheme.surfaceVariant
                    else
                        MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            event.method,
                            style = MaterialTheme.typography.titleSmall
                        )

                        Text(
                            if (event.success) "SUCCESS" else "ERROR"
                        )
                    }

                    Text(
                        event.result,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (loading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp)
                )
                Text("Oczekiwanie na odpowiedź serwera...")
            }
        }
    }
}

package com.example.client_mobile

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.client_mobile.net.NetworkClient
import com.example.client_mobile.net.WebApiClient
import com.example.client_mobile.protocol.GameMessage
import com.example.client_mobile.protocol.MessageType
import com.example.client_mobile.protocol.payload.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    App()
                }
            }
        }
    }
}

// ============ ЭКРАНЫ ============

private sealed interface Screen {
    data object Auth : Screen
    data object Lobby : Screen
    data class Room(val roomId: Long) : Screen
}

private data class CellUi(
    val revealed: Boolean = false,
    val flagged: Boolean = false,
    val mine: Boolean = false,
    val exploded: Boolean = false,
    val neighbors: Int = -1
)

private data class RoomUi(
    val roomId: Long = 0,
    val state: String = "WAITING",
    val rows: Int = 0,
    val cols: Int = 0,
    val totalMines: Int = 0,
    val players: List<RoomUpdatePush.PlayerState> = emptyList(),
    val board: List<List<CellUi>> = emptyList()
)

@Composable
private fun App() {
    val scope = rememberCoroutineScope()

    var screen by remember { mutableStateOf<Screen>(Screen.Auth) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    var webUrl by remember { mutableStateOf("http://10.0.2.2:8080") }
    var serverHost by remember { mutableStateOf("10.0.2.2") }
    var serverPort by remember { mutableStateOf("9000") }

    var client by remember { mutableStateOf<NetworkClient?>(null) }
    var token by remember { mutableStateOf<String?>(null) }
    var myUserId by remember { mutableStateOf(-1L) }
    var myName by remember { mutableStateOf("") }

    var rooms by remember { mutableStateOf<List<ListRoomsResponse.RoomInfo>>(emptyList()) }
    var room by remember { mutableStateOf(RoomUi()) }

    var reconnecting by remember { mutableStateOf(false) }

    // ---- Обработка push'ей от игрового сервера ----
    fun applyRoomUpdate(push: RoomUpdatePush) {
        val prev = room
        val rows = if (push.rows > 0) push.rows else prev.rows
        val cols = if (push.cols > 0) push.cols else prev.cols

        val board: MutableList<MutableList<CellUi>> =
            if (prev.board.size == rows && (rows == 0 || prev.board[0].size == cols) && rows > 0) {
                prev.board.map { row -> row.toMutableList() }.toMutableList()
            } else {
                MutableList(rows) { MutableList(cols) { CellUi() } }
            }

        push.changedCells?.forEach { cs ->
            if (cs.row in 0 until rows && cs.col in 0 until cols) {
                board[cs.row][cs.col] = CellUi(
                    revealed = cs.revealed,
                    flagged = cs.flagged,
                    mine = cs.mine,
                    exploded = cs.exploded,
                    neighbors = cs.neighborMines
                )
            }
        }

        room = RoomUi(
            roomId = push.roomId,
            state = push.state ?: "WAITING",
            rows = rows,
            cols = cols,
            totalMines = push.totalMines,
            players = push.players ?: emptyList(),
            board = board.map { it.toList() }
        )
        screen = Screen.Room(push.roomId)
    }

    fun handleMessage(msg: GameMessage) {
        when (msg.type) {
            MessageType.ROOM_UPDATE_PUSH -> applyRoomUpdate(msg.payload as RoomUpdatePush)
            MessageType.ROOM_FINISHED_PUSH -> {
                val fin = msg.payload as RoomFinishedPush
                status = fin.message ?: "Игра окончена"
                room = RoomUi()
                screen = Screen.Lobby
            }
            MessageType.LOGIN_RESPONSE -> {
                val resp = msg.payload as LoginResponse
                if (resp.success && resp.roomId > 0) {
                    status = "Соединение восстановлено, комната ${resp.roomId}"
                    screen = Screen.Room(resp.roomId)
                }
            }
            else -> Unit
        }
    }

    fun attach(nc: NetworkClient) {
        nc.addListener { msg -> scope.launch(Dispatchers.Main) { handleMessage(msg) } }
    }

    fun startReconnect() {
        if (reconnecting) return
        val savedToken = token ?: return
        reconnecting = true
        scope.launch {
            repeat(15) { attempt ->
                status = "Переподключение ${attempt + 1}/15..."
                delay(2_500)
                try {
                    val nc = NetworkClient(serverHost, serverPort.toIntOrNull() ?: 9000)
                    nc.connect()
                    val resp = nc.loginWithToken(savedToken)
                    if (resp.success) {
                        client = nc
                        attach(nc)
                        nc.onDisconnected = { scope.launch(Dispatchers.Main) { startReconnect() } }
                        reconnecting = false
                        status = if (resp.roomId > 0)
                            "Соединение восстановлено" else "Онлайн"
                        return@launch
                    }
                    nc.close()
                } catch (e: Exception) {
                    Log.w("Mobile", "Reconnect failed", e)
                }
            }
            reconnecting = false
            status = "Не удалось переподключиться. Войдите заново."
            screen = Screen.Auth
            client = null
        }
    }

    fun refreshRooms(nc: NetworkClient) {
        scope.launch {
            try {
                val resp: ListRoomsResponse = nc.request(
                    MessageType.LIST_ROOMS_REQUEST,
                    ListRoomsRequest(),
                    MessageType.LIST_ROOMS_RESPONSE,
                    ListRoomsResponse::class.java
                )
                rooms = resp.rooms ?: emptyList()
            } catch (e: Exception) {
                status = "Не удалось получить список комнат: ${e.message}"
            }
        }
    }

    fun connectWithToken(web: WebApiClient, auth: WebApiClient.AuthResult) {
        busy = true
        status = "Подключаемся к игровому серверу..."
        scope.launch {
            try {
                val port = serverPort.toInt()
                val nc = NetworkClient(serverHost, port)
                nc.connect()
                val resp = nc.loginWithToken(auth.token)
                if (!resp.success) {
                    nc.close()
                    status = "Ошибка: ${resp.message}"
                    return@launch
                }

                token = auth.token
                myUserId = resp.userId
                myName = auth.username
                client = nc
                attach(nc)
                nc.onDisconnected = { scope.launch(Dispatchers.Main) { startReconnect() } }

                status = "Добро пожаловать, ${auth.username}"
                screen = if (resp.roomId > 0) Screen.Room(resp.roomId) else Screen.Lobby
                refreshRooms(nc)
            } catch (e: Exception) {
                Log.e("Mobile", "Login failed", e)
                status = "Ошибка: ${e.message}"
            } finally {
                busy = false
            }
        }
    }

    when (val current = screen) {
        is Screen.Auth -> AuthScreen(
            status = status,
            busy = busy,
            webUrl = webUrl,
            serverHost = serverHost,
            serverPort = serverPort,
            onWebUrlChange = { webUrl = it },
            onHostChange = { serverHost = it },
            onPortChange = { serverPort = it },
            onSubmit = { mode, username, password ->
                busy = true
                status = if (mode == AuthMode.LOGIN) "Входим..." else "Регистрируемся..."
                scope.launch {
                    try {
                        val web = WebApiClient(webUrl)
                        val auth = withContext(Dispatchers.IO) {
                            if (mode == AuthMode.LOGIN) web.login(username, password)
                            else web.register(username, password)
                        }
                        connectWithToken(web, auth)
                    } catch (e: Exception) {
                        busy = false
                        status = "Ошибка: ${e.message}"
                    }
                }
            }
        )

        is Screen.Lobby -> LobbyScreen(
            status = status,
            busy = busy,
            rooms = rooms,
            myName = myName,
            onRefresh = { client?.let { refreshRooms(it) } },
            onCreate = { difficulty, name ->
                val nc = client
                if (nc != null) {
                    scope.launch {
                        try {
                            val resp: CreateRoomResponse = nc.request(
                                MessageType.CREATE_ROOM_REQUEST,
                                CreateRoomRequest(difficulty, name),
                                MessageType.CREATE_ROOM_RESPONSE,
                                CreateRoomResponse::class.java
                            )
                            if (!resp.success) {
                                status = resp.message ?: "Не удалось создать комнату"
                            } else {
                                refreshRooms(nc)
                            }
                        } catch (e: Exception) {
                            status = "Ошибка: ${e.message}"
                        }
                    }
                }
            },
            onJoin = { roomId ->
                val nc = client
                if (nc != null) {
                    scope.launch {
                        try {
                            val resp: JoinRoomResponse = nc.request(
                                MessageType.JOIN_ROOM_REQUEST,
                                JoinRoomRequest(roomId),
                                MessageType.JOIN_ROOM_RESPONSE,
                                JoinRoomResponse::class.java
                            )
                            if (!resp.success) status = resp.message ?: "Не удалось войти"
                        } catch (e: Exception) {
                            status = "Ошибка: ${e.message}"
                        }
                    }
                }
            },
            onLogout = {
                client?.close()
                client = null
                token = null
                room = RoomUi()
                screen = Screen.Auth
            }
        )

        is Screen.Room -> RoomScreen(
            room = room,
            myUserId = myUserId,
            status = status,
            onDig = { r, c -> client?.send(MessageType.DIG_REQUEST, DigRequest(r, c)) },
            onFlag = { r, c -> client?.send(MessageType.FLAG_REQUEST, FlagRequest(r, c)) },
            onStart = { client?.send(MessageType.START_ROOM_REQUEST, StartRoomRequest()) },
            onLeave = {
                val nc = client
                if (nc != null) {
                    scope.launch {
                        try {
                            nc.request(
                                MessageType.LEAVE_ROOM_REQUEST,
                                LeaveRoomRequest(),
                                MessageType.LEAVE_ROOM_RESPONSE,
                                LeaveRoomResponse::class.java
                            )
                        } catch (_: Exception) {
                        }
                        room = RoomUi()
                        screen = Screen.Lobby
                        refreshRooms(nc)
                    }
                } else {
                    room = RoomUi()
                    screen = Screen.Auth
                }
            }
        )
    }
}

// ============ ЭКРАН ВХОДА / РЕГИСТРАЦИИ ============

private enum class AuthMode { LOGIN, REGISTER }

@Composable
private fun AuthScreen(
    status: String,
    busy: Boolean,
    webUrl: String,
    serverHost: String,
    serverPort: String,
    onWebUrlChange: (String) -> Unit,
    onHostChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onSubmit: (AuthMode, String, String) -> Unit
) {
    var mode by remember { mutableStateOf(AuthMode.LOGIN) }
    var username by remember { mutableStateOf("android_test") }
    var password by remember { mutableStateOf("1234") }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(16.dp))
        Text("Сапёр", style = MaterialTheme.typography.headlineMedium)
        Text(
            if (mode == AuthMode.LOGIN) "Вход в аккаунт" else "Новый аккаунт",
            style = MaterialTheme.typography.titleMedium
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { mode = AuthMode.LOGIN },
                enabled = mode != AuthMode.LOGIN
            ) { Text("Вход") }
            OutlinedButton(
                onClick = { mode = AuthMode.REGISTER },
                enabled = mode != AuthMode.REGISTER
            ) { Text("Регистрация") }
        }

        OutlinedTextField(username, { username = it },
            label = { Text("Имя") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(password, { password = it },
            label = { Text("Пароль") }, modifier = Modifier.fillMaxWidth())

        Text("Серверы", style = MaterialTheme.typography.labelMedium)
        OutlinedTextField(webUrl, onWebUrlChange,
            label = { Text("Web API (http)") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(serverHost, onHostChange,
                label = { Text("Игровой сервер") },
                modifier = Modifier.weight(2f))
            OutlinedTextField(serverPort, onPortChange,
                label = { Text("Порт") },
                modifier = Modifier.weight(1f))
        }

        Button(
            enabled = !busy && username.isNotBlank() && password.isNotBlank(),
            onClick = { onSubmit(mode, username.trim(), password) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                when {
                    busy -> "Ждём..."
                    mode == AuthMode.LOGIN -> "Войти"
                    else -> "Создать аккаунт"
                }
            )
        }

        Text(status, style = MaterialTheme.typography.bodyMedium)
        Text(
            "Web API выдаёт токен, игровой сервер его проверяет.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ============ ЛОББИ ============

@Composable
private fun LobbyScreen(
    status: String,
    busy: Boolean,
    rooms: List<ListRoomsResponse.RoomInfo>,
    myName: String,
    onRefresh: () -> Unit,
    onCreate: (String, String) -> Unit,
    onJoin: (Long) -> Unit,
    onLogout: () -> Unit
) {
    var difficulty by remember { mutableStateOf("EASY") }
    var roomName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Лобби", style = MaterialTheme.typography.headlineSmall)
            TextButton(onClick = onLogout) { Text("Выйти") }
        }

        Text("Вы: $myName", style = MaterialTheme.typography.bodyMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onRefresh, enabled = !busy) { Text("Обновить") }
            listOf("EASY", "MEDIUM", "HARD").forEach { d ->
                OutlinedButton(
                    onClick = { difficulty = d },
                    enabled = difficulty != d
                ) { Text(d) }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                roomName,
                { roomName = it },
                label = { Text("Название комнаты") },
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { onCreate(difficulty, roomName.trim()) }) {
                Text("Создать")
            }
        }

        Text(status, style = MaterialTheme.typography.bodySmall)

        Divider()

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(rooms) { info ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                info.roomName ?: "Комната ${info.roomId}",
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${info.difficulty} · ${info.players}/${info.maxPlayers} · ${info.state}",
                                fontSize = 12.sp
                            )
                        }
                        Button(
                            enabled = info.state == "WAITING" &&
                                    info.players < info.maxPlayers,
                            onClick = { onJoin(info.roomId) }
                        ) { Text("Войти") }
                    }
                }
            }
        }
    }
}

// ============ ИГРОВАЯ КОМНАТА ============

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoomScreen(
    room: RoomUi,
    myUserId: Long,
    status: String,
    onDig: (Int, Int) -> Unit,
    onFlag: (Int, Int) -> Unit,
    onStart: () -> Unit,
    onLeave: () -> Unit
) {
    val me = room.players.firstOrNull { it.userId == myUserId }
    val isOwner = me?.owner == true
    val flags = room.players.sumOf { it.flagsPlaced }

    Column(
        modifier = Modifier.fillMaxSize().padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "Комната ${room.roomId} · ${room.state}",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "Мины: ${room.totalMines} · Флаги: $flags",
                    fontSize = 12.sp
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isOwner && room.state == "WAITING") {
                    Button(onClick = onStart) { Text("Начать") }
                }
                OutlinedButton(onClick = onLeave) { Text("Выйти") }
            }
        }

        if (status.isNotBlank()) {
            Text(status, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            room.players.forEach { p ->
                Text(
                    buildString {
                        append(p.username ?: "?")
                        if (p.owner) append(" ★")
                        if (!p.connected) append(" (offline)")
                        if (!p.alive) append(" (выбыл)")
                    },
                    fontSize = 11.sp,
                    color = if (p.connected) Color.Unspecified else Color.Gray
                )
            }
        }

        if (room.rows > 0 && room.cols > 0) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(room.cols),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(1.dp),
                horizontalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                items(room.rows * room.cols) { index ->
                    val r = index / room.cols
                    val c = index % room.cols
                    val cell = room.board.getOrNull(r)?.getOrNull(c) ?: CellUi()
                    CellBox(cell, onClick = { onDig(r, c) }, onLongClick = { onFlag(r, c) })
                }
            }
        } else {
            Text("Ждём игроков...", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CellBox(cell: CellUi, onClick: () -> Unit, onLongClick: () -> Unit) {
    val bg = when {
        cell.exploded -> Color(0xE74C3C)
        cell.mine && cell.revealed -> Color(0xBDC3C7)
        cell.flagged -> Color(0xFFE082)
        cell.revealed -> Color(0xE8E8E8)
        else -> Color(0xBDBDBD)
    }
    val text = when {
        cell.flagged && !cell.revealed -> "🚩"
        cell.mine && cell.revealed -> "💣"
        cell.revealed && cell.neighbors > 0 -> cell.neighbors.toString()
        else -> ""
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(bg)
            .combinedClickable(
                onClick = { if (cell.revealed) Unit else onClick() },
                onLongClick = { if (!cell.revealed) onLongClick() }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

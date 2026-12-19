package net.minittu.dllocalsound.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import net.minittu.dllocalsound.api
import net.minittu.dllocalsound.data.Collection

@Composable
private fun TextDialog(title: String, initial: String, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(text, { text = it }, singleLine = true) },
        confirmButton = { TextButton(onClick = { if (text.isNotBlank()) onOk(text.trim()) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
    )
}

@Composable
fun CollectionsScreen(modifier: Modifier, onOpen: (Int) -> Unit) {
    var list by remember { mutableStateOf<List<Collection>?>(null) }
    var creating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun load() { list = runCatching { api.collections() }.getOrDefault(list ?: emptyList()) }
    LaunchedEffect(Unit) { load() }

    Box(modifier.statusBarsPadding()) {
        val l = list
        if (l == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        } else {
            LazyColumn {
                item { Text("プレイリスト", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 32.dp)) }
                if (l.isEmpty()) item { Text("プレイリストはまだありません", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp)) }
                items(l, key = { it.id }) { c ->
                    ListItem(
                        headlineContent = { Text(c.name) },
                        trailingContent = { Text("${c.count}作品") },
                        modifier = Modifier.clickable { onOpen(c.id) },
                    )
                }
            }
        }
        FloatingActionButton(
            onClick = { creating = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) { Icon(Icons.Filled.Add, "作成") }
    }
    if (creating) {
        TextDialog("新しいプレイリスト", "", { creating = false }) { name ->
            creating = false
            scope.launch { runCatching { api.createCollection(name) }; load() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionScreen(id: Int, modifier: Modifier, onBack: () -> Unit, onOpenWork: (Int) -> Unit) {
    var c by remember(id) { mutableStateOf<Collection?>(null) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun load() { c = runCatching { api.collection(id) }.getOrNull() }
    LaunchedEffect(id) { load() }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(c?.name.orEmpty()) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "戻る") } },
                actions = {
                    if (c != null) {
                        IconButton(onClick = { renaming = true }) { Icon(Icons.Filled.Edit, "名前変更") }
                        IconButton(onClick = { deleting = true }) { Icon(Icons.Filled.Delete, "削除") }
                    }
                },
            )
        },
    ) { pad ->
        val works = c?.works
        if (works == null) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(140.dp),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(pad),
            ) {
                items(works, key = { it.id }) { w -> WorkCard(w, onClick = { onOpenWork(w.id) }) }
            }
        }
    }
    if (renaming) {
        TextDialog("名前を変更", c?.name.orEmpty(), { renaming = false }) { name ->
            renaming = false
            scope.launch { runCatching { api.renameCollection(id, name) }; load() }
        }
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("「${c?.name}」を削除しますか?") },
            text = { Text("作品は削除されません") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = false
                    scope.launch { runCatching { api.deleteCollection(id) }.onSuccess { onBack() } }
                }) { Text("削除") }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("キャンセル") } },
        )
    }
}

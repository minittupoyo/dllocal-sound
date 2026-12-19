package net.minittu.dllocalsound.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AssistChip
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import net.minittu.dllocalsound.api
import net.minittu.dllocalsound.data.Work

class HomeViewModel : ViewModel() {
    var recent by mutableStateOf<List<Work>>(emptyList())
        private set
    var added by mutableStateOf<List<Work>>(emptyList())
        private set
    var genres by mutableStateOf<List<String>>(emptyList())
        private set
    var refreshing by mutableStateOf(false)
        private set
    val listState = LazyListState()

    init { load() }

    fun load() {
        viewModelScope.launch {
            refreshing = true
            runCatching {
                val played = async { api.works(sort = "played", limit = 50).works.associateBy { it.id } }
                val prog = async { api.recent(10) }
                val byId = played.await()
                recent = prog.await().mapNotNull { byId[it.workId] }
                added = api.works(sort = "added", limit = 10).works
                genres = api.facets().genres.take(12).map { it.name }
            }
            refreshing = false
        }
    }
}

@androidx.compose.material3.ExperimentalMaterial3Api
@Composable
fun HomeScreen(vm: HomeViewModel, modifier: Modifier, onOpenWork: (Int) -> Unit, onSeeAll: (String, Map<String, String>) -> Unit) {
    PullToRefreshBox(isRefreshing = vm.refreshing, onRefresh = vm::load, modifier = modifier) {
        LazyColumn(
            state = vm.listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                Text(
                    "ホーム", style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.statusBarsPadding().padding(start = 20.dp, top = 20.dp, end = 20.dp),
                )
            }
            if (vm.recent.isNotEmpty()) {
                item { SectionTitle("続きから聴く") { onSeeAll("played", emptyMap()) } }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(vm.recent, key = { it.id }) { w ->
                            WorkCard(w, onClick = { onOpenWork(w.id) }, modifier = Modifier.width(260.dp))
                        }
                    }
                }
            }
            if (vm.genres.isNotEmpty()) {
                item { SectionTitle("ジャンルから探す", null) }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(vm.genres, key = { it }) { name ->
                            AssistChip(onClick = { onSeeAll("added", mapOf("genre" to name)) }, label = { Text(name) })
                        }
                    }
                }
            }
            if (vm.added.isNotEmpty()) {
                item { SectionTitle("新着") { onSeeAll("added", emptyMap()) } }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(vm.added, key = { it.id }) { w ->
                            WorkCard(w, onClick = { onOpenWork(w.id) }, modifier = Modifier.width(200.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String, onSeeAll: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 24.dp, bottom = 8.dp).heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (onSeeAll != null) TextButton(onClick = onSeeAll) { Text("すべて") }
    }
}

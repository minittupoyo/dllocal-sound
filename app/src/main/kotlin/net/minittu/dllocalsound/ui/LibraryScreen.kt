package net.minittu.dllocalsound.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import net.minittu.dllocalsound.api
import net.minittu.dllocalsound.data.Facet
import net.minittu.dllocalsound.data.Facets
import net.minittu.dllocalsound.data.Work
import net.minittu.dllocalsound.data.statusLabels
import net.minittu.dllocalsound.data.workTypeLabels

val sortLabels = linkedMapOf(
    "added" to "追加順", "title" to "タイトル", "maker" to "サークル",
    "release" to "発売日", "rating" to "評価", "played" to "再生順",
)

private val tabLabels = listOf("作品", "サークル", "声優", "お気に入り")

class LibraryViewModel : ViewModel() {
    var tab by mutableIntStateOf(0)
        private set
    var grid by mutableStateOf(true)
        private set
    var query by mutableStateOf("")
        private set
    var sort by mutableStateOf("added")
        private set
    var filter by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var works by mutableStateOf<List<Work>>(emptyList())
        private set
    var total by mutableIntStateOf(0)
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var facets by mutableStateOf<Facets?>(null)
        private set

    val gridState = LazyGridState()
    private var job: Job? = null
    private var next = 0

    init {
        reload()
        viewModelScope.launch { facets = runCatching { api.facets() }.getOrNull() }
    }

    private fun effectiveFilter() = filter + if (tab == 3) mapOf("favorite" to "1") else emptyMap()

    fun selectTab(i: Int) {
        tab = i
        if (i == 0 || i == 3) reload()
    }

    fun toggleGrid() { grid = !grid }
    fun onQuery(q: String) { query = q; reload(debounce = true) }
    fun onSort(s: String) { sort = s; reload() }
    fun onFilter(f: Map<String, String>) { filter = f; reload() }

    fun pick(key: String, value: String) {
        filter = filter + (key to value)
        tab = 0
        reload()
    }

    fun apply(sort: String, filter: Map<String, String> = emptyMap()) {
        this.sort = sort
        this.filter = filter
        query = ""
        tab = 0
        reload()
    }

    fun reload(debounce: Boolean = false) {
        job?.cancel()
        job = viewModelScope.launch {
            if (debounce) delay(350)
            loading = true
            error = null
            try {
                val p = api.works(query, sort, effectiveFilter())
                works = p.works
                total = p.total
                next = p.next
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                error = e.message
            } finally {
                loading = false
            }
        }
    }

    fun loadMore() {
        if (loading || next >= total) return
        job = viewModelScope.launch {
            loading = true
            try {
                val p = api.works(query, sort, effectiveFilter(), offset = next)
                works = works + p.works
                total = p.total
                next = p.next
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                error = e.message
            } finally {
                loading = false
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(vm: LibraryViewModel, modifier: Modifier, onOpenWork: (Int) -> Unit) {
    var searching by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var filterSheet by remember { mutableStateOf(false) }
    val hint = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier.background(MaterialTheme.colorScheme.background),
    ) {
        Column(Modifier.statusBarsPadding()) {
            if (searching) {
                Row(Modifier.fillMaxWidth().height(56.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        vm.query, vm::onQuery, singleLine = true, modifier = Modifier.weight(1f),
                        placeholder = { Text("タイトル・サークル・声優・ジャンル", fontSize = 14.sp, maxLines = 1) },
                        shape = RoundedCornerShape(28.dp),
                    )
                    IconButton(onClick = { searching = false; vm.onQuery("") }) { Icon(Icons.Filled.Close, "閉じる") }
                }
            } else {
                Row(Modifier.fillMaxWidth().height(72.dp).padding(start = 20.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("ライブラリ", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { searching = true }) { Icon(Icons.Filled.Search, "検索") }
                }
            }
            PrimaryTabRow(selectedTabIndex = vm.tab, containerColor = Color.Transparent) {
                tabLabels.forEachIndexed { i, label ->
                    Tab(selected = vm.tab == i, onClick = { vm.selectTab(i) }, text = { Text(label, maxLines = 1) })
                }
            }
        }

        when (vm.tab) {
            1 -> FacetList(vm.facets?.makers.orEmpty()) { vm.pick("maker", it) }
            2 -> FacetList(vm.facets?.creators?.get("voice_by").orEmpty()) { vm.pick("creator", it) }
            else -> WorkList(
                vm, onOpenWork,
                controls = {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = vm.filter.isNotEmpty(), onClick = { filterSheet = true },
                            label = { Text(if (vm.filter.isEmpty()) "絞り込み" else "絞り込み ${vm.filter.size}") },
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { vm.toggleGrid() }) {
                            if (vm.grid) Icon(Icons.AutoMirrored.Filled.List, "リスト表示") else Icon(Icons.Filled.GridView, "グリッド表示")
                        }
                        Box {
                            IconButton(onClick = { sortMenu = true }) { Icon(Icons.AutoMirrored.Filled.Sort, "並び替え") }
                            DropdownMenu(sortMenu, { sortMenu = false }) {
                                sortLabels.forEach { (k, v) ->
                                    DropdownMenuItem(
                                        text = { Text(v, color = if (k == vm.sort) MaterialTheme.colorScheme.primary else Color.Unspecified) },
                                        onClick = { vm.onSort(k); sortMenu = false },
                                    )
                                }
                            }
                        }
                    }
                },
            )
        }
    }

    if (filterSheet) {
        @OptIn(ExperimentalMaterial3Api::class)
        ModalBottomSheet(onDismissRequest = { filterSheet = false }) {
            FilterSheet(vm.facets, vm.filter) { vm.onFilter(it); filterSheet = false }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkList(vm: LibraryViewModel, onOpenWork: (Int) -> Unit, controls: @Composable () -> Unit) {
    val grid = vm.gridState
    val nearEnd by remember {
        derivedStateOf { (grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) > grid.layoutInfo.totalItemsCount - 8 }
    }
    LaunchedEffect(grid) { snapshotFlow { nearEnd }.filter { it }.collect { vm.loadMore() } }

    PullToRefreshBox(isRefreshing = false, onRefresh = { vm.reload() }) {
        LazyVerticalGrid(
            state = grid,
            columns = GridCells.Fixed(if (vm.grid) 2 else 1),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(if (vm.grid) 16.dp else 2.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { controls() }
            if (vm.error != null) {
                item(span = { GridItemSpan(maxLineSpan) }) { Text(vm.error!!, color = MaterialTheme.colorScheme.error) }
            }
            items(vm.works, key = { it.id }) { w ->
                if (vm.grid) WorkCard(w, onClick = { onOpenWork(w.id) }) else WorkRow(w, onClick = { onOpenWork(w.id) })
            }
            if (vm.loading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(Modifier.size(28.dp))
                    }
                }
            } else if (vm.works.isEmpty() && vm.error == null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text("作品がありません", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
                }
            }
        }
    }
}

@Composable
private fun FacetList(items: List<Facet>, onPick: (String) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
        items(items, key = { it.name }) { f ->
            Row(
                Modifier.fillMaxWidth().clickable { onPick(f.name) }.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(f.name, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text("${f.count}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSheet(facets: Facets?, initial: Map<String, String>, onApply: (Map<String, String>) -> Unit) {
    var f by remember { mutableStateOf(initial) }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            @Composable
            fun group(title: String, key: String, opts: List<Pair<String, String>>) {
                if (opts.isEmpty()) return
                Text(title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    opts.forEach { (v, label) ->
                        FilterChip(
                            selected = f[key] == v,
                            onClick = { f = if (f[key] == v) f - key else f + (key to v) },
                            label = { Text(label) },
                        )
                    }
                }
            }
            fun List<Facet>.o(max: Int = 60) = take(max).map { it.name to "${it.name} (${it.count})" }
            group("状態", "status", statusLabels.map { it.key to it.value })
            if (facets != null) {
                group("年齢区分", "age", facets.ages.o())
                group("タイプ", "work_type", facets.workTypes.take(60).map { it.name to "${workTypeLabels[it.name] ?: it.name} (${it.count})" })
                group("声優", "creator", facets.creators["voice_by"].orEmpty().o())
                group("サークル", "maker", facets.makers.o())
                group("ジャンル", "genre", facets.genres.o(80))
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { f = emptyMap() }) { Text("解除") }
            Button(onClick = { onApply(f) }) { Text("適用") }
        }
    }
}

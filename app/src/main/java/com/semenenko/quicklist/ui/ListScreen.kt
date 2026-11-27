package com.semenenko.quicklist.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.os.SystemClock
import android.Manifest
import android.content.pm.PackageManager
import android.speech.SpeechRecognizer
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Stop
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.core.content.ContextCompat
import com.semenenko.quicklist.util.QuickParser
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.semenenko.quicklist.R
import com.semenenko.quicklist.data.ItemEntity
import com.semenenko.quicklist.data.REPEAT_NONE
import com.semenenko.quicklist.util.SortMode
import com.semenenko.quicklist.util.buildShareText
import com.semenenko.quicklist.util.formatDue
import com.semenenko.quicklist.util.sortItems
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ListDialog { RENAME, DELETE, SORT, CLEAR, PASTE }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ListScreen(vm: AppViewModel, listId: Long, focusInput: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(listId) { vm.select(listId) }

    val listState by vm.currentList.collectAsState()
    val allItems by vm.currentItems.collectAsState()
    val titles by vm.knownTitles.collectAsState()

    // Guard against stale data while switching between lists.
    val list = listState?.takeIf { it.id == listId }
    val items = remember(allItems, listId) { allItems.filter { it.listId == listId } }

    var input by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<ItemEntity?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<ListDialog?>(null) }
    var showDone by rememberSaveable { mutableStateOf(true) }
    var pasteInitial by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    val sortMode = SortMode.fromOrdinal(list?.sortMode ?: 2)
    val sorted = remember(items, sortMode) { sortItems(items, sortMode) }
    val sortedActive = remember(sorted) { sorted.filter { !it.done } }
    val sortedCompleted = remember(items, sortMode) {
        val done = items.filter { it.done }
        if (sortMode == SortMode.MANUAL) sortItems(done, sortMode)
        else done.sortedByDescending { it.doneAt ?: 0L }
    }
    val baseOrder = remember(sortedActive, sortedCompleted) {
        sortedActive.map { it.id } + sortedCompleted.map { it.id }
    }
    val itemsById = remember(items) { items.associateBy { it.id } }
    var pendingItemOrder by remember(listId) { mutableStateOf<List<Long>?>(null) }
    val displayOrder = remember(baseOrder, pendingItemOrder, itemsById) {
        val pending = pendingItemOrder
        if (pending == null) baseOrder
        else pending.filter { it in itemsById } + baseOrder.filter { it !in pending }
    }
    val displayItems = remember(displayOrder, itemsById) { displayOrder.mapNotNull(itemsById::get) }
    val active = remember(displayItems) { displayItems.filter { !it.done } }
    val completed = remember(displayItems) { displayItems.filter { it.done } }

    val lazyListState = rememberLazyListState()
    var draggingItemId by remember(listId) { mutableStateOf<Long?>(null) }
    var itemDragOffset by remember(listId) { mutableFloatStateOf(0f) }
    var lastAutoScrollAt by remember { mutableLongStateOf(0L) }
    val edgeThreshold = with(LocalDensity.current) { 56.dp.toPx() }

    LaunchedEffect(baseOrder, pendingItemOrder) {
        val pending = pendingItemOrder ?: return@LaunchedEffect
        val pendingIds = pending.toSet()
        if (baseOrder.filter { it in pendingIds } == pending) pendingItemOrder = null
    }

    fun startItemDrag(itemId: Long) {
        draggingItemId = itemId
        itemDragOffset = 0f
        lastAutoScrollAt = 0L
    }

    fun dragItem(itemId: Long, deltaY: Float) {
        if (draggingItemId != itemId) return
        val item = itemsById[itemId] ?: return
        val group = if (item.done) completed else active
        val groupIndex = group.indexOfFirst { it.id == itemId }
        if (groupIndex < 0) return
        val draggedInfo = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemId }
            ?: return
        var offset = itemDragOffset + deltaY
        val center = draggedInfo.offset + draggedInfo.size / 2f + offset
        val direction = when {
            groupIndex > 0 -> {
                val neighbor = group[groupIndex - 1]
                val info = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == neighbor.id }
                if (info != null && center < info.offset + info.size / 2f) -1 else 0
            }
            else -> 0
        }.let { previousDirection ->
            if (previousDirection != 0) previousDirection else {
                val neighbor = group.getOrNull(groupIndex + 1)
                val info = neighbor?.let { target ->
                    lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == target.id }
                }
                if (info != null && center > info.offset + info.size / 2f) 1 else 0
            }
        }

        if (direction != 0) {
            val neighbor = group[groupIndex + direction]
            val neighborInfo = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == neighbor.id }
            val from = displayOrder.indexOf(itemId)
            if (neighborInfo != null && from >= 0) {
                val reordered = displayOrder.toMutableList()
                val to = from + direction
                reordered.add(to, reordered.removeAt(from))
                pendingItemOrder = reordered
                val distance = neighborInfo.size
                offset += if (direction < 0) distance else -distance
            }
        }
        itemDragOffset = offset

        val now = SystemClock.uptimeMillis()
        val viewport = lazyListState.layoutInfo
        val scrollDirection = when {
            center < viewport.viewportStartOffset + edgeThreshold -> -1
            center > viewport.viewportEndOffset - edgeThreshold -> 1
            else -> 0
        }
        if (scrollDirection != 0 && now - lastAutoScrollAt > 35L) {
            lastAutoScrollAt = now
            scope.launch {
                val consumed = lazyListState.scrollBy(scrollDirection * 12f)
                itemDragOffset += consumed
            }
        }
    }

    fun finishItemDrag() {
        val order = pendingItemOrder
        if (order != null && order != baseOrder) vm.reorderItems(listId, order)
        draggingItemId = null
        itemDragOffset = 0f
    }

    val activeTitles = remember(items) { items.filter { !it.done }.map { it.title.lowercase() }.toSet() }
    val suggestions = remember(input, titles, activeTitles) {
        val q = input.substringAfterLast(',').substringAfterLast(';').trim().lowercase()
        titles.asSequence()
            .filter { t ->
                val lower = t.lowercase()
                lower !in activeTitles && lower != q &&
                        (q.isEmpty() || lower.startsWith(q) || lower.contains(" $q"))
            }
            .take(10).toList()
    }

    val deletedText = stringResource(R.string.item_deleted)
    val undoText = stringResource(R.string.undo)
    val voiceUnavailable = stringResource(R.string.voice_unavailable)
    val voicePrompt = stringResource(R.string.voice_prompt)

    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(listId) {
        if (focusInput || vm.autoKeyboard) {
            delay(350)
            runCatching { focusRequester.requestFocus(); keyboard?.show() }
        }
    }

    fun submit() {
        val t = input.trim()
        if (t.isEmpty()) return
        vm.addFromInput(listId, t)
        input = ""
        runCatching { focusRequester.requestFocus() }
    }

    fun deleteItem(item: ItemEntity) {
        vm.deleteItem(item)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(deletedText, actionLabel = undoText)
            if (r == SnackbarResult.ActionPerformed) vm.restoreItem(item)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(list?.name.orEmpty(), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (list != null) {
                        IconButton(onClick = { dialog = ListDialog.SORT }) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.menu_sort))
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.more))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.rename)) },
                                    onClick = { menuOpen = false; dialog = ListDialog.RENAME }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.menu_share)) },
                                    onClick = {
                                        menuOpen = false
                                        val send = Intent(Intent.ACTION_SEND)
                                            .setType("text/plain")
                                            .putExtra(Intent.EXTRA_TEXT, buildShareText(list, items))
                                        context.startActivity(Intent.createChooser(send, null))
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.menu_paste)) },
                                    leadingIcon = { Icon(Icons.Default.ContentPaste, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        pasteInitial = clipboard.getText()?.text.orEmpty()
                                        dialog = ListDialog.PASTE
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.menu_uncheck_all)) },
                                    onClick = { menuOpen = false; vm.uncheckAll(listId) }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.menu_clear_done)) },
                                    onClick = { menuOpen = false; dialog = ListDialog.CLEAR }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(stringResource(R.string.menu_delete_list), color = MaterialTheme.colorScheme.error)
                                    },
                                    onClick = { menuOpen = false; dialog = ListDialog.DELETE }
                                )
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            InputBar(
                value = input,
                onValueChange = { input = it },
                hint = stringResource(R.string.input_hint_item),
                suggestions = suggestions,
                focusRequester = focusRequester,
                onSubmit = { submit() },
                onSuggestion = { vm.addTitle(listId, it); input = "" },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (items.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.list_progress, completed.size, items.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
                LinearProgressIndicator(
                    progress = { completed.size.toFloat() / items.size },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                state = lazyListState,
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                if (list != null && items.isEmpty()) {
                    item(key = "empty") {
                        Column(
                            Modifier.fillMaxWidth().padding(48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.Checklist, contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            )
                            Spacer(Modifier.size(12.dp))
                            Text(stringResource(R.string.empty_list_title), style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(R.string.empty_list_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }

                items(active, key = { it.id }) { item ->
                    SwipeRow(Modifier.animateItem(), onDelete = { deleteItem(item) }) {
                        ItemRow(
                            item = item,
                            isDragging = draggingItemId == item.id,
                            dragOffset = itemDragOffset,
                            onDragStart = { startItemDrag(item.id) },
                            onDrag = { dragItem(item.id, it) },
                            onDragEnd = { finishItemDrag() },
                            onToggle = { vm.toggle(item) },
                            onClick = { editing = item }
                        )
                    }
                }

                if (completed.isNotEmpty()) {
                    item(key = "completed_header") {
                        Row(
                            Modifier.fillMaxWidth().clickable { showDone = !showDone }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(R.string.completed_count, completed.size),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                if (showDone) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (showDone) {
                        items(completed, key = { it.id }) { item ->
                            SwipeRow(Modifier.animateItem(), onDelete = { deleteItem(item) }) {
                                ItemRow(
                                    item = item,
                                    isDragging = draggingItemId == item.id,
                                    dragOffset = itemDragOffset,
                                    onDragStart = { startItemDrag(item.id) },
                                    onDrag = { dragItem(item.id, it) },
                                    onDragEnd = { finishItemDrag() },
                                    onToggle = { vm.toggle(item) },
                                    onClick = { editing = item }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // ---- Dialogs ----
    editing?.let { item ->
        ItemEditDialog(
            item = item,
            onDismiss = { editing = null },
            onSave = { vm.updateItem(it); editing = null },
            onDelete = { editing = null; deleteItem(item) }
        )
    }

    if (list != null) {
        when (dialog) {
            ListDialog.RENAME -> EditListDialog(
                initialName = list.name,
                initialIcon = list.icon,
                onConfirm = { name, icon ->
                    vm.updateList(list.copy(name = name.trim(), icon = icon))
                    dialog = null
                },
                onDismiss = { dialog = null }
            )
            ListDialog.DELETE -> ConfirmDialog(
                title = stringResource(R.string.delete_list_title),
                message = stringResource(R.string.delete_list_msg, list.name),
                confirmText = stringResource(R.string.delete),
                onConfirm = { dialog = null; vm.deleteList(listId); onBack() },
                onDismiss = { dialog = null }
            )
            ListDialog.CLEAR -> ConfirmDialog(
                title = stringResource(R.string.clear_done_title),
                message = stringResource(R.string.clear_done_msg),
                confirmText = stringResource(R.string.clear),
                onConfirm = { vm.clearDone(listId); dialog = null },
                onDismiss = { dialog = null }
            )
            ListDialog.SORT -> AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text(stringResource(R.string.sort_title)) },
                text = {
                    Column {
                        SortMode.entries.forEach { mode ->
                            Row(
                                Modifier.fillMaxWidth()
                                    .selectable(
                                        selected = mode == sortMode,
                                        role = Role.RadioButton,
                                        onClick = {
                                            vm.updateList(list.copy(sortMode = mode.ordinal))
                                            dialog = null
                                        }
                                    )
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = mode == sortMode, onClick = null)
                                Spacer(Modifier.width(12.dp))
                                Text(stringResource(mode.label))
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.cancel)) }
                }
            )
            ListDialog.PASTE -> PasteDialog(
                initial = pasteInitial,
                onAdd = { vm.addPasted(listId, it); dialog = null },
                onDismiss = { dialog = null }
            )
            null -> Unit
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeRow(modifier: Modifier, onDelete: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else false
        }
    )
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        },
        content = { content() }
    )
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ItemRow(
    item: ItemEntity,
    isDragging: Boolean,
    dragOffset: Float,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onToggle: () -> Unit,
    onClick: () -> Unit
) {
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val ctx = LocalContext.current
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    val detail = listOf(item.note, item.quantity).filter { it.isNotBlank() }.joinToString(" · ")
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 3.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    if (item.done) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                    else MaterialTheme.colorScheme.surface
                )
                .pointerInput(item.id) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { currentOnDragStart() },
                        onDragEnd = { currentOnDragEnd() },
                        onDragCancel = { currentOnDragEnd() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            currentOnDrag(dragAmount.y)
                        }
                    )
                }
                .clickable(onClick = onClick)
                .graphicsLayer {
                    translationY = if (isDragging) dragOffset else 0f
                    scaleX = if (isDragging) 1.02f else 1f
                    scaleY = if (isDragging) 1.02f else 1f
                    shadowElevation = if (isDragging) 10.dp.toPx() else 0f
                }
                .zIndex(if (isDragging) 1f else 0f)
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = item.done, onCheckedChange = { onToggle() })
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.bodyLarge,
                        textDecoration = if (item.done) TextDecoration.LineThrough else null,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = if (item.done) subtle else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                if (detail.isNotBlank()) {
                    Text(
                        detail, style = MaterialTheme.typography.bodySmall, color = subtle,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                val due = item.dueAt
                if (due != null) {
                    val overdue = !item.done && due < System.currentTimeMillis()
                    val c = if (overdue) MaterialTheme.colorScheme.error else subtle
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = c, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(formatDue(ctx, due), style = MaterialTheme.typography.bodySmall, color = c)
                        if (item.repeat != REPEAT_NONE) {
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Default.Repeat, contentDescription = null, tint = c, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
            if (item.priority > 0 && !item.done) {
                Icon(
                    Icons.Default.Flag, contentDescription = null,
                    tint = if (item.priority >= 2) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun InputBar(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    suggestions: List<String>,
    focusRequester: FocusRequester,
    onSubmit: () -> Unit,
    onSuggestion: (String) -> Unit
) {
    Surface(tonalElevation = 3.dp, shadowElevation = 4.dp) {
        Column(Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))) {
            if (suggestions.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.padding(top = 8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(suggestions, key = { it }) { s ->
                        SuggestionChip(onClick = { onSuggestion(s) }, label = { Text(s) })
                    }
                }
            }
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(1f).focusRequester(focusRequester),
                    placeholder = { Text(hint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSubmit() }),
                    trailingIcon = {
                        VoiceFieldActions(
                            text = value,
                            onTextChange = onValueChange,
                            separator = ", "
                        )
                    }
                )
                Spacer(Modifier.width(8.dp))
                FilledIconButton(onClick = onSubmit, enabled = value.isNotBlank()) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.send))
                }
            }
        }
    }
}

@Composable
private fun PasteDialog(
    initial: String,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    val count = remember(text) { QuickParser.parseShared(text).size }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.paste_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    maxLines = 10,
                    trailingIcon = {
                        VoiceFieldActions(
                            text = text,
                            onTextChange = { text = it },
                            separator = "\n"
                        )
                    },
                    placeholder = { Text(stringResource(R.string.paste_hint)) }
                )
                Text(
                    stringResource(R.string.paste_count, count),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        },
        confirmButton = {
            TextButton(enabled = count > 0, onClick = { onAdd(text) }) { Text(stringResource(R.string.add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

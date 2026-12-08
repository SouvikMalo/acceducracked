package com.souvik.sudarshan

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.launch

/* ---------- iOS dark palette ---------- */
object Ios {
    val Bg = Color(0xFF000000)
    val Card = Color(0xFF1C1C1E)
    val Raised = Color(0xFF2C2C2E)
    val Thumb = Color(0xFF636366)
    val Line = Color(0xFF38383A)
    val Secondary = Color(0xFF8E8E93)
    val Chevron = Color(0xFF48484A)
    val Blue = Color(0xFF0A84FF)
    val Red = Color(0xFFFF453A)
    val Orange = Color(0xFFFF9F0A)
    val Green = Color(0xFF30D158)
    val Indigo = Color(0xFF5E5CE6)
}

fun Kind.tint(): Color = when (this) {
    Kind.LECTURE -> Ios.Red; Kind.DPP -> Ios.Orange; Kind.NOTES -> Ios.Green; Kind.OTHER -> Ios.Indigo
}

fun Kind.icon(): ImageVector = when (this) {
    Kind.LECTURE -> Icons.Filled.PlayArrow
    Kind.DPP -> Icons.Filled.Edit
    Kind.NOTES -> Icons.AutoMirrored.Filled.List
    Kind.OTHER -> Icons.Filled.Info
}

fun openLink(ctx: Context, url: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(ctx, "No app on this phone can open this link", Toast.LENGTH_SHORT).show()
    }
}

/** iOS-style press: a slight shrink and dim instead of a ripple. */
@Composable
fun Modifier.pressable(onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(
        if (pressed) 0.96f else 1f,
        spring(stiffness = Spring.StiffnessMediumLow), label = "press"
    )
    return this
        .graphicsLayer { scaleX = s; scaleY = s; alpha = if (pressed) 0.8f else 1f }
        .clickable(src, null, onClick = onClick)
}

/* ---------- App root ---------- */
@Composable
fun SudarshanApp(resumeTick: Int) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var lib by remember { mutableStateOf<Library?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var lastSync by remember { mutableLongStateOf(0L) }

    suspend fun sync(manual: Boolean) {
        if (!manual && System.currentTimeMillis() - lastSync < 20_000) return
        if (manual) refreshing = true
        try {
            lib = Repo.fetch(ctx)
            problem = null
            lastSync = System.currentTimeMillis()
        } catch (e: Exception) {
            problem = if (lib == null)
                "Can't reach Sudarshan XII. Check your internet, then pull down to try again."
            else "You're offline. Showing the last saved list."
        }
        refreshing = false
    }

    LaunchedEffect(resumeTick) {
        if (lib == null) lib = Repo.loadCached(ctx)
        sync(manual = false)
    }

    val chapter = lib?.chapters?.firstOrNull { it.id == openId }
    val close: () -> Unit = {
        openId?.let { id ->
            lib?.chapters?.firstOrNull { it.id == id }?.let { c -> Repo.markSeen(ctx, c.items.map { it.url }) }
            lib = lib?.cleared(id)
        }
        openId = null
    }
    BackHandler(enabled = chapter != null, onBack = close)

    MaterialTheme(colorScheme = darkColorScheme(primary = Ios.Blue, background = Ios.Bg, surface = Ios.Bg)) {
        Box(Modifier.fillMaxSize().background(Ios.Bg)) {
            AnimatedContent(
                targetState = chapter,
                contentKey = { it?.id },
                transitionSpec = {
                    val forward = targetState != null
                    val t = tween<androidx.compose.ui.unit.IntOffset>(380, easing = EaseOutCubic)
                    (if (forward)
                        slideInHorizontally(t) { it } togetherWith
                                (slideOutHorizontally(t) { -it / 4 } + fadeOut(tween(380)))
                    else
                        (slideInHorizontally(t) { -it / 4 } + fadeIn(tween(380))) togetherWith
                                slideOutHorizontally(t) { it })
                        .apply { targetContentZIndex = if (forward) 1f else 0f }
                        .using(SizeTransform(clip = false))
                },
                label = "nav"
            ) { c ->
                if (c == null) HomeScreen(
                    lib = lib, refreshing = refreshing, problem = problem,
                    onRefresh = { scope.launch { sync(manual = true) } },
                    onOpen = { openId = it.id }
                ) else ChapterScreen(c, onBack = close, onOpenItem = { openLink(ctx, it.url) })
            }
        }
    }
}

/* ---------- Shared pieces ---------- */
@Composable
fun NewPill(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier
            .clip(CircleShape)
            .background(Ios.Blue)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold
    )
}

@Composable
fun Artwork(url: String?, title: String, modifier: Modifier) {
    Box(
        modifier.background(Brush.linearGradient(listOf(Color(0xFF16324F), Color(0xFF2E1A47)))),
        contentAlignment = Alignment.Center
    ) {
        Text(title.take(1), color = Color.White.copy(alpha = 0.35f), fontSize = 44.sp, fontWeight = FontWeight.Bold)
        if (url != null) AsyncImage(
            model = ImageRequest.Builder(LocalContext.current).data(url).crossfade(250).build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
    }
}

/** Translucent bar that fades in once the large title scrolls away, like UIKit's navigation bar. */
@Composable
fun CompactBar(title: String, visible: Float, top: Dp, leading: (@Composable BoxScope.() -> Unit)? = null) {
    Box(Modifier.fillMaxWidth().height(top + 48.dp)) {
        Box(
            Modifier.matchParentSize()
                .graphicsLayer { alpha = visible }
                .background(Color(0xF0101012))
        )
        HorizontalDivider(
            Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = visible },
            thickness = 0.5.dp, color = Ios.Line
        )
        Text(
            title,
            Modifier.align(Alignment.BottomCenter).padding(start = 64.dp, end = 64.dp, bottom = 13.dp)
                .graphicsLayer { alpha = visible },
            color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        leading?.invoke(this)
    }
}

/* ---------- Home ---------- */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    lib: Library?,
    refreshing: Boolean,
    problem: String?,
    onRefresh: () -> Unit,
    onOpen: (Chapter) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val grid = rememberLazyGridState()
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val collapsed by remember { derivedStateOf { grid.firstVisibleItemIndex > 0 || grid.firstVisibleItemScrollOffset > 110 } }
    val barAlpha by animateFloatAsState(if (collapsed) 1f else 0f, tween(200), label = "bar")
    val title = lib?.title ?: "Sudarshan XII"

    val chapters = remember(lib, query) {
        lib?.chapters.orEmpty().filter { c ->
            query.isBlank() || c.title.contains(query, true) || c.subject.contains(query, true) ||
                    c.items.any { it.title.contains(query, true) }
        }
    }

    Box(Modifier.fillMaxSize()) {
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(160.dp),
                state = grid,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + 8.dp, bottom = bottom + 32.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.padding(top = 36.dp)) {
                        Text(
                            title, color = Color.White, fontSize = 34.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            lib?.tagline ?: "Class XII lectures and practice sheets, sorted by chapter.",
                            color = Ios.Secondary, fontSize = 15.sp, lineHeight = 20.sp
                        )
                        Spacer(Modifier.height(16.dp))
                        SearchField(query) { query = it }
                        if (problem != null && lib != null) {
                            Spacer(Modifier.height(12.dp))
                            Text(problem, color = Ios.Orange, fontSize = 13.sp)
                        }
                    }
                }

                when {
                    lib == null && problem == null -> item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(Modifier.fillMaxWidth().padding(top = 80.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Ios.Secondary, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                        }
                    }
                    lib == null -> item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            Modifier.fillMaxWidth().padding(top = 72.dp, start = 24.dp, end = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(problem!!, color = Ios.Secondary, fontSize = 15.sp, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(18.dp))
                            Text(
                                "Try again",
                                Modifier.clip(CircleShape).background(Ios.Blue).pressable(onRefresh)
                                    .padding(horizontal = 22.dp, vertical = 11.dp),
                                color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp
                            )
                        }
                    }
                    chapters.isEmpty() && query.isNotBlank() -> item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            "No chapters or files match \u201C$query\u201D.",
                            Modifier.fillMaxWidth().padding(top = 48.dp),
                            color = Ios.Secondary, fontSize = 15.sp, textAlign = TextAlign.Center
                        )
                    }
                    chapters.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            "Chapters will appear here as soon as they're added to the website.",
                            Modifier.fillMaxWidth().padding(top = 48.dp),
                            color = Ios.Secondary, fontSize = 15.sp, textAlign = TextAlign.Center
                        )
                    }
                }

                items(chapters, key = { it.id }) { c -> ChapterCard(c) { onOpen(c) } }

                if (!lib?.updated.isNullOrBlank()) item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "Updated ${lib!!.updated}", Modifier.fillMaxWidth().padding(top = 8.dp),
                        color = Ios.Chevron, fontSize = 12.sp, textAlign = TextAlign.Center
                    )
                }
            }
        }
        CompactBar(title, barAlpha, top)
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(38.dp).clip(RoundedCornerShape(10.dp)).background(Ios.Card)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Search, null, tint = Ios.Secondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text("Search chapters and files", color = Ios.Secondary, fontSize = 16.sp)
            BasicTextField(
                value, onChange, singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                cursorBrush = SolidColor(Ios.Blue),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) Icon(
            Icons.Filled.Clear, "Clear search", tint = Ios.Secondary,
            modifier = Modifier.size(20.dp).clip(CircleShape).clickable { onChange("") }
        )
    }
}

@Composable
fun ChapterCard(c: Chapter, onClick: () -> Unit) {
    Column(Modifier.pressable(onClick)) {
        Box {
            Artwork(c.thumbnail, c.title, Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp)))
            if (c.newCount > 0) NewPill("${c.newCount} new", Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            c.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 19.sp
        )
        val files = "${c.items.size} ${if (c.items.size == 1) "file" else "files"}"
        Text(
            if (c.subject.isBlank()) files else "${c.subject}, $files",
            color = Ios.Secondary, fontSize = 13.sp
        )
    }
}

/* ---------- Chapter ---------- */
@Composable
fun ChapterScreen(c: Chapter, onBack: () -> Unit, onOpenItem: (Material) -> Unit) {
    val kinds = remember(c) { Kind.entries.filter { k -> c.items.any { it.kind == k } } }
    var filter by rememberSaveable(c.id) { mutableStateOf<Kind?>(null) }
    val list = rememberLazyListState()
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val collapsed by remember { derivedStateOf { list.firstVisibleItemIndex > 1 || (list.firstVisibleItemIndex == 1 && list.firstVisibleItemScrollOffset > 60) } }
    val barAlpha by animateFloatAsState(if (collapsed) 1f else 0f, tween(200), label = "bar")

    Box(Modifier.fillMaxSize().background(Ios.Bg)) {
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = bottom + 40.dp)) {
            item(key = "hero") {
                Box(
                    Modifier.fillMaxWidth().aspectRatio(16f / 10f).graphicsLayer {
                        // gentle parallax while the hero is on screen
                        if (list.firstVisibleItemIndex == 0) translationY = list.firstVisibleItemScrollOffset * 0.45f
                    }
                ) {
                    Artwork(c.thumbnail, c.title, Modifier.matchParentSize())
                    Box(
                        Modifier.matchParentSize().background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.45f),
                                0.3f to Color.Transparent,
                                0.75f to Color.Transparent,
                                1f to Ios.Bg
                            )
                        )
                    )
                }
            }
            item(key = "title") {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 14.dp)) {
                    if (c.subject.isNotBlank()) Text(c.subject, color = Ios.Blue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        c.title, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp, lineHeight = 34.sp
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${c.items.size} ${if (c.items.size == 1) "file" else "files"}" +
                                if (c.newCount > 0) ", ${c.newCount} new" else "",
                        color = Ios.Secondary, fontSize = 15.sp
                    )
                }
            }
            if (kinds.size > 1) item(key = "segments") {
                Segmented(listOf<Kind?>(null) + kinds, filter) { filter = it }
            }

            val f = filter
            val groups = if (f == null) kinds.map { k -> k to c.items.filter { it.kind == k } }
            else listOf(f to c.items.filter { it.kind == f })

            groups.forEach { (k, items) ->
                item(key = "h-${k.name}") {
                    Text(
                        k.header, Modifier.padding(start = 32.dp, top = 22.dp, bottom = 7.dp),
                        color = Ios.Secondary, fontSize = 13.sp
                    )
                }
                item(key = "g-${k.name}") { InsetGroup(items, onOpenItem) }
            }

            if (c.items.isEmpty()) item {
                Text(
                    "Files for this chapter will appear here once they're added to the website.",
                    Modifier.fillMaxWidth().padding(32.dp),
                    color = Ios.Secondary, fontSize = 15.sp, textAlign = TextAlign.Center
                )
            }
        }

        CompactBar(c.title, barAlpha, top) {
            Box(
                Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 6.dp)
                    .size(36.dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f * (1f - barAlpha)))
                    .pressable(onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Back",
                    tint = if (collapsed) Ios.Blue else Color.White, modifier = Modifier.size(30.dp)
                )
            }
        }
    }
}

@Composable
fun Segmented(options: List<Kind?>, selected: Kind?, onSelect: (Kind?) -> Unit) {
    BoxWithConstraints(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(34.dp)
            .clip(RoundedCornerShape(9.dp)).background(Ios.Card).padding(2.dp)
    ) {
        val w = maxWidth / options.size
        val idx = options.indexOf(selected).coerceAtLeast(0)
        val x by animateDpAsState(w * idx, spring(dampingRatio = 0.82f, stiffness = 520f), label = "seg")
        Box(
            Modifier.offset(x = x).width(w).fillMaxHeight()
                .clip(RoundedCornerShape(7.dp)).background(Ios.Thumb)
        )
        Row(Modifier.fillMaxSize()) {
            options.forEach { o ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable(
                        remember { MutableInteractionSource() }, null
                    ) { onSelect(o) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        o?.short ?: "All", color = Color.White, fontSize = 13.sp,
                        fontWeight = if (o == selected) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
fun InsetGroup(items: List<Material>, onOpen: (Material) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(12.dp)).background(Ios.Card)) {
        items.forEachIndexed { i, m ->
            MaterialRow(m) { onOpen(m) }
            if (i < items.lastIndex) HorizontalDivider(Modifier.padding(start = 60.dp), thickness = 0.5.dp, color = Ios.Line)
        }
    }
}

@Composable
fun MaterialRow(m: Material, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Row(
        Modifier.fillMaxWidth()
            .background(if (pressed) Ios.Raised else Color.Transparent)
            .clickable(src, null, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(start = 14.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(m.kind.tint()),
            contentAlignment = Alignment.Center
        ) { Icon(m.kind.icon(), null, tint = Color.White, modifier = Modifier.size(19.dp)) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            Text(m.title, color = Color.White, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(m.note.ifBlank { Repo.sourceLabel(m.url) }, color = Ios.Secondary, fontSize = 13.sp, maxLines = 1)
        }
        if (m.isNew) NewPill("New", Modifier.padding(start = 8.dp))
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
            tint = Ios.Chevron, modifier = Modifier.padding(start = 2.dp).size(24.dp)
        )
    }
}

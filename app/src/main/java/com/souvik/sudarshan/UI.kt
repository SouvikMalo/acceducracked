package com.souvik.sudarshan

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/* ---------- Colours (matches the website, dark + light) ---------- */
val Blue = Color(0xFF0A84FF)

data class Palette(
    val dark: Boolean,
    val hero: Color,
    val section: Color,
    val card: Color,
    val sheet: Color,
    val raised: Color,
    val text: Color,
    val secondary: Color,
    val line: Color,
    val closeBg: Color,
    val chevron: Color,
    val chip: Color,
    val field: Color,
    val fieldBorder: Color,
    val pill: Color,
    val titleTop: Color,
    val titleBottom: Color,
    val glowBlue: Color,
    val glowPurple: Color,
    val glowAmber: Color
)

val DarkPalette = Palette(
    dark = true, hero = Color(0xFF000000), section = Color(0xFF111112), card = Color(0xFF1C1C1E),
    sheet = Color(0xFF1C1C1E), raised = Color(0xFF2A2A2D), text = Color.White, secondary = Color(0xFF8E8E93),
    line = Color(0xFF38383A), closeBg = Color(0xFF3A3A3C), chevron = Color(0xFF636366),
    chip = Color(0x22FFFFFF), field = Color(0x1FFFFFFF), fieldBorder = Color(0x26FFFFFF), pill = Color(0xFF48484A),
    titleTop = Color.White, titleBottom = Color(0xFF9C9CA1),
    glowBlue = Color(0x66123A5E), glowPurple = Color(0x5534124A), glowAmber = Color(0x44402A08)
)

val LightPalette = Palette(
    dark = false, hero = Color(0xFFFFFFFF), section = Color(0xFFF2F2F7), card = Color.White,
    sheet = Color.White, raised = Color(0xFFF2F2F7), text = Color.Black, secondary = Color(0xFF6E6E73),
    line = Color(0xFFD8D8DC), closeBg = Color(0xFFE9E9EB), chevron = Color(0xFFC4C4C7),
    chip = Color(0x0F000000), field = Color(0x0D000000), fieldBorder = Color(0x14000000), pill = Color.White,
    titleTop = Color(0xFF1C1C1E), titleBottom = Color(0xFF6E6E73),
    glowBlue = Color(0x88CFE4FF), glowPurple = Color(0x77EBDDFF), glowAmber = Color(0x66FFEBC7)
)

val LocalPalette = staticCompositionLocalOf { DarkPalette }

fun Kind.color(): Color = when (this) {
    Kind.VIDEO -> Color(0xFFFF453A); Kind.NOTES -> Blue
    Kind.DPP -> Color(0xFFFF9F0A); Kind.LINK -> Color(0xFF5E5CE6)
}

fun Kind.iconRes(): Int = when (this) {
    Kind.VIDEO -> R.drawable.ic_video; Kind.NOTES -> R.drawable.ic_doc
    Kind.DPP -> R.drawable.ic_dpp; Kind.LINK -> R.drawable.ic_link
}

fun Material.subtitle(): String = note.ifBlank {
    when (kind) {
        Kind.VIDEO -> "YouTube video"
        Kind.NOTES -> if (Repo.isDrive(url)) "Notes (Drive)" else "Notes"
        Kind.DPP -> if (Repo.isDrive(url)) "Practice sheet (Drive)" else "Practice sheet"
        Kind.LINK -> Repo.host(url)
    }
}

fun Kind.action(): String = when (this) {
    Kind.VIDEO -> "Watch"; Kind.NOTES, Kind.DPP -> "PDF"; Kind.LINK -> "Open"
}

/* ---------- Search ---------- */
fun Folder.matches(q: String) = title.contains(q, true) || items.any { it.title.contains(q, true) }

fun Chapter.matches(q: String) =
    q.isEmpty() || title.contains(q, true) || subject.contains(q, true) || folders.any { it.matches(q) }

/** Index of the first folder that matches, so the sheet can open it straight away. */
fun Chapter.matchedFolder(q: String): Int = if (q.isEmpty()) -1 else folders.indexOfFirst { it.matches(q) }

fun openLink(ctx: Context, url: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(ctx, "No app on this phone can open this link", Toast.LENGTH_SHORT).show()
    }
}

/** iOS-style press: slight shrink and dim instead of a ripple. */
@Composable
fun Modifier.pressable(onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.97f else 1f, spring(stiffness = Spring.StiffnessMediumLow), label = "press")
    return this
        .graphicsLayer { scaleX = s; scaleY = s; alpha = if (pressed) 0.85f else 1f }
        .clickable(src, null, onClick = onClick)
}

/* ---------- App root ---------- */
@Composable
fun SudarshanApp(resumeTick: Int, onDarkChange: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val fontFamily = remember { AppFonts.load(ctx) }
    var dark by remember { mutableStateOf(Repo.isDark(ctx)) }
    var source by remember { mutableStateOf(Repo.getSource(ctx)) }
    val libs = remember { mutableStateMapOf<Source, Library>() }
    val missing = remember { mutableStateMapOf<Source, Boolean>() }
    val problems = remember { mutableStateMapOf<Source, String>() }
    val lastSyncs = remember { mutableMapOf<Source, Long>() }
    val lib = libs[source]
    val problem = problems[source]
    var refreshing by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var subjectName by rememberSaveable { mutableStateOf<String?>(null) }
    var sheetId by rememberSaveable { mutableStateOf<String?>(null) }
    var sheetVisible by rememberSaveable { mutableStateOf(false) }

    suspend fun sync(src: Source, manual: Boolean) {
        val recent = System.currentTimeMillis() - (lastSyncs[src] ?: 0L) < 20_000
        if (!manual && recent && (libs[src] != null || missing[src] == true)) return
        if (manual) refreshing = true
        try {
            val fresh = Repo.fetch(ctx, src)
            if (fresh == null) {
                libs.remove(src)
                missing[src] = true
            } else {
                libs[src] = fresh
                missing[src] = false
            }
            problems.remove(src)
            lastSyncs[src] = System.currentTimeMillis()
        } catch (e: Exception) {
            problems[src] = if (libs[src] == null)
                "Can't reach ${src.label}. Check your internet, then pull down to try again."
            else "You're offline. Showing the last saved list."
        }
        refreshing = false
    }

    LaunchedEffect(resumeTick, source) {
        if (libs[source] == null) Repo.loadCached(ctx, source)?.let { libs[source] = it }
        sync(source, manual = false)
    }

    val sheetChapter = lib?.chapters?.firstOrNull { it.id == sheetId }
    val close: () -> Unit = {
        if (sheetVisible) {
            sheetChapter?.let { c ->
                Repo.markSeen(ctx, c.items.map { it.url })
                libs[source]?.let { libs[source] = it.cleared(c.id) }
            }
            sheetVisible = false
        }
    }
    val subjects = remember(lib) { lib?.subjects().orEmpty() }
    val subject = subjects.firstOrNull { it.name == subjectName }
    BackHandler(enabled = sheetVisible, onBack = close)
    BackHandler(enabled = !sheetVisible && subject != null) { subjectName = null }
    BackHandler(enabled = !sheetVisible && subject == null && query.isNotEmpty()) { query = "" }

    val palette = if (dark) DarkPalette else LightPalette
    val blurRadius by animateDpAsState(if (sheetVisible) 18.dp else 0.dp, tween(320), label = "blur")

    MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = Blue) else lightColorScheme(primary = Blue)) {
        CompositionLocalProvider(
            LocalPalette provides palette,
            LocalTextStyle provides TextStyle(fontFamily = fontFamily)
        ) {
            Box(Modifier.fillMaxSize().background(palette.section)) {
                Box(
                    Modifier.fillMaxSize()
                        // real blur needs Android 12+; older phones get the dim scrim only
                        .then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(blurRadius) else Modifier)
                ) {
                    AnimatedContent(
                        targetState = subject,
                        contentKey = { it?.name },
                        transitionSpec = {
                            val forward = targetState != null
                            val t = tween<IntOffset>(380, easing = EaseOutCubic)
                            (if (forward)
                                slideInHorizontally(t) { it } togetherWith
                                        (slideOutHorizontally(t) { -it / 4 } + fadeOut(tween(380)))
                            else
                                (slideInHorizontally(t) { -it / 4 } + fadeIn(tween(380))) togetherWith
                                        slideOutHorizontally(t) { it })
                                .apply { targetContentZIndex = if (forward) 1f else 0f }
                                .using(SizeTransform(clip = false))
                        },
                        label = "subjects"
                    ) { s ->
                        if (s == null) HomeScreen(
                            lib = lib, subjects = subjects, refreshing = refreshing, problem = problem,
                            source = source, missing = missing[source] == true,
                            onSourceChange = {
                                if (it != source) {
                                    source = it
                                    Repo.setSource(ctx, it)
                                    subjectName = null
                                    query = ""
                                }
                            },
                            query = query, onQueryChange = { query = it },
                            onRefresh = { scope.launch { sync(source, manual = true) } },
                            onOpenSubject = { subjectName = it.name },
                            onOpen = { sheetId = it.id; sheetVisible = true },
                            onToggleTheme = {
                                dark = !dark
                                Repo.setDark(ctx, dark)
                                onDarkChange(dark)
                            }
                        ) else SubjectScreen(
                            s, refreshing,
                            onRefresh = { scope.launch { sync(source, manual = true) } },
                            onBack = { subjectName = null },
                            onOpen = { sheetId = it.id; sheetVisible = true }
                        )
                    }
                }
                ChapterSheet(sheetChapter, sheetVisible, query.trim(), close) { openLink(ctx, it.url) }
            }
        }
    }
}

/* ---------- Shared ---------- */
@Composable
fun Artwork(url: String?, title: String, modifier: Modifier, letterSize: Int = 44) {
    Box(
        modifier.background(Brush.linearGradient(listOf(Color(0xFF16324F), Color(0xFF2E1A47)))),
        contentAlignment = Alignment.Center
    ) {
        Text(title.take(1), color = Color.White.copy(alpha = 0.4f), fontSize = letterSize.sp, fontWeight = FontWeight.Bold)
        if (url != null) AsyncImage(
            model = ImageRequest.Builder(LocalContext.current).data(url).crossfade(250).build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
    }
}

@Composable
fun NewDot() {
    Box(Modifier.padding(end = 8.dp).size(8.dp).clip(CircleShape).background(Blue))
}

/* ---------- Home ---------- */
private val SubjectColors = listOf(
    listOf(Color(0xFFFFCB45), Color(0xFFFFA41C)),
    listOf(Color(0xFF5AC8FA), Color(0xFF0A84FF)),
    listOf(Color(0xFF6BE585), Color(0xFF30B050)),
    listOf(Color(0xFFBF5AF2), Color(0xFF7D3CCF)),
    listOf(Color(0xFFFF6482), Color(0xFFFF375F)),
    listOf(Color(0xFF64D2FF), Color(0xFF30B0C7))
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    lib: Library?,
    subjects: List<Subject>,
    refreshing: Boolean,
    problem: String?,
    source: Source,
    missing: Boolean,
    onSourceChange: (Source) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenSubject: (Subject) -> Unit,
    onOpen: (Chapter) -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val pastHero by remember { derivedStateOf { list.firstVisibleItemIndex > 0 } }
    val scrim by animateFloatAsState(if (pastHero) 1f else 0f, label = "scrim")
    val q = query.trim()
    val chapters = remember(lib, q) { lib?.chapters.orEmpty().filter { it.matches(q) } }
    val grouped = lib?.hasSubjects == true
    val showSubjects = grouped && q.isEmpty()

    Box(modifier.fillMaxSize().background(p.section)) {
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = list,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottom + 32.dp)
            ) {
                item(key = "hero") {
                    Hero(
                        title = lib?.title ?: source.fallbackTitle,
                        tagline = lib?.tagline ?: source.fallbackTagline,
                        source = source,
                        onSourceChange = onSourceChange,
                        top = top,
                        query = query,
                        onQueryChange = onQueryChange,
                        onSubmit = { scope.launch { list.animateScrollToItem(1) } },
                        onToggleTheme = onToggleTheme
                    )
                }
                item(key = "section") {
                    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 40.dp, bottom = 20.dp)) {
                        Text(
                            (if (q.isEmpty()) lib?.title ?: source.fallbackTitle else "Search").uppercase(),
                            color = p.secondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            when { q.isNotEmpty() -> "Results"; grouped -> "Subjects"; else -> "Chapters" },
                            color = p.text, fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp
                        )
                        if (problem != null && lib != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(problem, color = Color(0xFFFF9F0A), fontSize = 13.sp)
                        }
                    }
                }

                when {
                    missing && lib == null -> item { NothingHere() }
                    lib == null && problem == null -> item {
                        Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = p.secondary, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                        }
                    }
                    lib == null -> item {
                        Column(
                            Modifier.fillMaxWidth().padding(top = 32.dp, start = 24.dp, end = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(problem ?: "", color = p.secondary, fontSize = 15.sp, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(18.dp))
                            Text(
                                "Try again",
                                Modifier.clip(CircleShape).background(Blue).pressable(onRefresh)
                                    .padding(horizontal = 22.dp, vertical = 11.dp),
                                color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp
                            )
                        }
                    }
                    chapters.isEmpty() && q.isNotEmpty() -> item {
                        Text(
                            "Nothing matches \u201C$q\u201D. Try a subject, chapter, lecture or \u201Cnotes\u201D.",
                            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                            color = p.secondary, fontSize = 15.sp, textAlign = TextAlign.Center
                        )
                    }
                    chapters.isEmpty() -> item { NothingHere() }
                }

                if (showSubjects) {
                    itemsIndexed(subjects, key = { _, s -> "subject-" + s.name }) { i, s ->
                        SubjectCard(s, i, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) { onOpenSubject(s) }
                    }
                } else {
                    items(chapters, key = { it.id }) { c ->
                        ChapterCard(c, q, grouped && q.isNotEmpty(), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 18.dp)) { onOpen(c) }
                    }
                }

                if (!lib?.updated.isNullOrBlank() && q.isEmpty()) item {
                    Text(
                        "Updated ${lib?.updated}", Modifier.fillMaxWidth().padding(top = 6.dp),
                        color = p.chevron, fontSize = 12.sp, textAlign = TextAlign.Center
                    )
                }
            }
        }
        // keeps the status bar readable once the hero has scrolled away
        Box(
            Modifier.fillMaxWidth().height(top)
                .graphicsLayer { alpha = scrim }
                .background(p.section.copy(alpha = 0.95f))
        )
    }
}

/** One card per subject: tap it to open that subject's chapters. */
@Composable
fun SubjectCard(s: Subject, index: Int, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.card)
            .pressable(onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(64.dp).clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(SubjectColors[index % SubjectColors.size])),
            contentAlignment = Alignment.Center
        ) { Icon(painterResource(R.drawable.ic_folder), null, tint = Color.White, modifier = Modifier.size(32.dp)) }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(s.name, color = p.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Row {
                val n = s.chapters.size
                Text("$n ${if (n == 1) "chapter" else "chapters"}", color = p.secondary, fontSize = 15.sp)
                if (s.newCount > 0) Text("   ${s.newCount} new", color = Blue, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = p.chevron, modifier = Modifier.size(24.dp))
    }
}

/** The chapters of one subject. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectScreen(
    s: Subject,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onOpen: (Chapter) -> Unit
) {
    val p = LocalPalette.current
    val list = rememberLazyListState()
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val collapsed by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 90 } }
    val barAlpha by animateFloatAsState(if (collapsed) 1f else 0f, tween(200), label = "bar")

    Box(Modifier.fillMaxSize().background(p.section)) {
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = list,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = top + 56.dp, bottom = bottom + 32.dp)
            ) {
                item(key = "header") {
                    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp)) {
                        Text("SUBJECT", color = p.secondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(s.name, color = p.text, fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
                        Spacer(Modifier.height(2.dp))
                        val n = s.chapters.size
                        Text(
                            "$n ${if (n == 1) "chapter" else "chapters"}, ${s.fileCount} files",
                            color = p.secondary, fontSize = 15.sp
                        )
                    }
                }
                items(s.chapters, key = { it.id }) { c ->
                    ChapterCard(c, "", false, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 18.dp)) { onOpen(c) }
                }
            }
        }

        // translucent bar with the back button; the title fades in once the large title scrolls away
        Box(Modifier.fillMaxWidth().height(top + 48.dp)) {
            Box(Modifier.matchParentSize().graphicsLayer { alpha = barAlpha }.background(p.section.copy(alpha = 0.95f)))
            HorizontalDivider(
                Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = barAlpha },
                thickness = 0.5.dp, color = p.line
            )
            Text(
                s.name,
                Modifier.align(Alignment.BottomCenter).padding(start = 64.dp, end = 64.dp, bottom = 13.dp)
                    .graphicsLayer { alpha = barAlpha },
                color = p.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Box(
                Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 5.dp)
                    .size(38.dp).clip(CircleShape).background(p.chip).pressable(onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Back", tint = Blue, modifier = Modifier.size(28.dp))
            }
        }
    }
}

@Composable
fun Hero(
    title: String,
    tagline: String,
    source: Source,
    onSourceChange: (Source) -> Unit,
    top: Dp,
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onToggleTheme: () -> Unit
) {
    val p = LocalPalette.current
    Box(
        Modifier.fillMaxWidth().background(p.hero).drawBehind {
            drawRect(Brush.radialGradient(listOf(p.glowBlue, Color.Transparent), Offset(0f, size.height * 0.25f), size.width * 0.75f))
            drawRect(Brush.radialGradient(listOf(p.glowPurple, Color.Transparent), Offset(size.width, size.height * 0.2f), size.width * 0.6f))
            drawRect(Brush.radialGradient(listOf(p.glowAmber, Color.Transparent), Offset(size.width * 0.55f, size.height * 1.05f), size.width * 0.6f))
        }
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = top + 76.dp, bottom = 60.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                title,
                style = LocalTextStyle.current.merge(
                    TextStyle(
                        brush = Brush.verticalGradient(listOf(p.titleTop, p.titleBottom)),
                        fontSize = 46.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.2).sp,
                        lineHeight = 52.sp, textAlign = TextAlign.Center
                    )
                )
            )
            Spacer(Modifier.height(14.dp))
            if (tagline.isNotBlank()) Text(tagline, color = p.secondary, fontSize = 17.sp, lineHeight = 24.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            SourceSwitch(source, onSourceChange)
            Spacer(Modifier.height(12.dp))
            SearchBar(query, onQueryChange, onSubmit)
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(top = top + 10.dp, end = 12.dp)
                .size(42.dp).clip(CircleShape).background(p.chip).pressable(onToggleTheme),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(if (p.dark) R.drawable.ic_sun else R.drawable.ic_moon),
                contentDescription = "Switch theme", tint = p.text, modifier = Modifier.size(21.dp)
            )
        }
    }
}

/** Rounded switch between the two libraries (Physics Dada / SomsClassroom). */
@Composable
fun SourceSwitch(selected: Source, onSelect: (Source) -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(14.dp)
    val options = Source.entries
    BoxWithConstraints(
        Modifier.widthIn(max = 460.dp).fillMaxWidth().height(46.dp)
            .clip(shape).background(p.field).border(0.5.dp, p.fieldBorder, shape).padding(3.dp)
    ) {
        val w = maxWidth / options.size
        val x by animateDpAsState(w * options.indexOf(selected), spring(dampingRatio = 0.82f, stiffness = 520f), label = "source")
        Box(Modifier.offset(x = x).width(w).fillMaxHeight().clip(RoundedCornerShape(11.dp)).background(p.pill))
        Row(Modifier.fillMaxSize()) {
            options.forEach { o ->
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .clickable(remember { MutableInteractionSource() }, null) { onSelect(o) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        o.label,
                        color = if (o == selected) p.text else p.secondary,
                        fontSize = 15.sp,
                        fontWeight = if (o == selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun NothingHere() {
    val p = LocalPalette.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Nothing to show here", color = p.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text("New lessons will appear as soon as they're added.", color = p.secondary, fontSize = 15.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun SearchBar(value: String, onChange: (String) -> Unit, onSubmit: () -> Unit) {
    val p = LocalPalette.current
    val focus = LocalFocusManager.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.widthIn(max = 460.dp).fillMaxWidth().height(50.dp)
            .clip(shape).background(p.field).border(0.5.dp, p.fieldBorder, shape)
            .padding(start = 14.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Search, null, tint = p.secondary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text(
                "Search chapters, lectures, notes", color = p.secondary, fontSize = 17.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(color = p.text, fontSize = 17.sp),
                cursorBrush = SolidColor(Blue),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); onSubmit() }),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(22.dp).clip(CircleShape).background(p.secondary.copy(alpha = 0.6f))
                    .clickable { onChange("") },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Close, "Clear search", tint = Color.White, modifier = Modifier.size(14.dp)) }
        }
    }
}

@Composable
fun ChapterCard(c: Chapter, q: String, showSubject: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.card).pressable(onClick)) {
        Artwork(c.thumbnail, c.title, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 18.dp)) {
            Text(c.title, color = p.text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Row {
                val n = c.items.size
                val files = "$n ${if (n == 1) "file" else "files"}"
                Text(
                    if (showSubject && c.subject.isNotBlank()) "${c.subject}, $files" else files,
                    color = p.secondary, fontSize = 15.sp
                )
                if (c.newCount > 0) Text("   ${c.newCount} new", color = Blue, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
            val hit = c.matchedFolder(q)
            if (hit >= 0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Found in ${c.folders[hit].title}", color = p.secondary, fontSize = 14.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Open", color = Blue, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Blue, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/* ---------- Chapter sheet ---------- */
@Composable
fun BoxScope.ChapterSheet(
    chapter: Chapter?,
    visible: Boolean,
    query: String,
    onClose: () -> Unit,
    onOpenItem: (Material) -> Unit
) {
    val p = LocalPalette.current
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp
    var dragY by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(visible) { if (visible) dragY = 0f }

    AnimatedVisibility(visible, enter = fadeIn(tween(300)), exit = fadeOut(tween(250))) {
        Box(
            Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = if (p.dark) 0.45f else 0.25f))
                .clickable(remember { MutableInteractionSource() }, null, onClick = onClose)
        )
    }

    if (chapter == null) return
    AnimatedVisibility(
        visible,
        modifier = Modifier.align(Alignment.BottomCenter),
        enter = slideInVertically(tween(420, easing = EaseOutCubic)) { it },
        exit = slideOutVertically(tween(280, easing = EaseInCubic)) { it }
    ) {
        // a search hit opens its folder straight away
        var open by remember(chapter.id) { mutableIntStateOf(chapter.matchedFolder(query)) }
        Column(
            Modifier.fillMaxWidth()
                .offset { IntOffset(0, dragY.roundToInt()) }
                .heightIn(max = maxHeight)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(p.sheet)
                .clickable(remember { MutableInteractionSource() }, null) { }   // swallow taps
        ) {
            // header: drag it down to close
            Row(
                Modifier.fillMaxWidth()
                    .draggable(
                        orientation = Orientation.Vertical,
                        state = rememberDraggableState { d -> dragY = (dragY + d).coerceAtLeast(0f) },
                        onDragStopped = { v ->
                            if (dragY > 220f || v > 1800f) onClose()
                            else animate(dragY, 0f, animationSpec = spring()) { value, _ -> dragY = value }
                        }
                    )
                    .padding(start = 16.dp, end = 14.dp, top = 22.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Artwork(chapter.thumbnail, chapter.title, Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)), letterSize = 20)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("CHAPTER", color = p.secondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)
                    Text(
                        chapter.title, color = p.text, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, letterSpacing = (-0.3).sp
                    )
                }
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(p.closeBg).pressable(onClose),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Close, "Close", tint = p.secondary, modifier = Modifier.size(20.dp)) }
            }
            HorizontalDivider(thickness = 0.5.dp, color = p.line)

            if (chapter.folders.isEmpty()) {
                Text(
                    "Files for this chapter will appear here once they're added to the website.",
                    Modifier.fillMaxWidth().padding(28.dp).padding(bottom = bottom),
                    color = p.secondary, fontSize = 15.sp, textAlign = TextAlign.Center
                )
            } else LazyColumn(contentPadding = PaddingValues(bottom = bottom + 12.dp)) {
                itemsIndexed(chapter.folders) { i, f ->
                    FolderBlock(f, expanded = open == i, onToggle = { open = if (open == i) -1 else i }, onOpenItem = onOpenItem)
                }
            }
        }
    }
}

@Composable
fun FolderBlock(f: Folder, expanded: Boolean, onToggle: () -> Unit, onOpenItem: (Material) -> Unit) {
    val p = LocalPalette.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val turn by animateFloatAsState(if (expanded) 90f else 0f, tween(250), label = "chev")

    Column {
        Row(
            Modifier.fillMaxWidth()
                .background(if (expanded || pressed) p.raised else Color.Transparent)
                .clickable(src, null, onClick = onToggle)
                .height(64.dp)
                .padding(start = 12.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(9.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFFFFCB45), Color(0xFFFFA41C)))),
                contentAlignment = Alignment.Center
            ) { Icon(painterResource(R.drawable.ic_folder), null, tint = Color.White, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.width(14.dp))
            if (f.newCount > 0) NewDot()
            Text(
                f.title, Modifier.weight(1f), color = p.text, fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            val n = f.items.size
            Text("$n ${if (n == 1) "item" else "items"}", color = p.secondary, fontSize = 15.sp)
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
                tint = if (expanded) Blue else p.chevron,
                modifier = Modifier.size(20.dp).rotate(turn)
            )
        }
        AnimatedVisibility(
            expanded,
            enter = expandVertically(tween(260, easing = EaseOutCubic)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(220)) + fadeOut(tween(150))
        ) {
            Column {
                f.items.forEach { m ->
                    HorizontalDivider(Modifier.padding(start = 12.dp), thickness = 0.5.dp, color = p.line)
                    ItemRow(m) { onOpenItem(m) }
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = p.line)
    }
}

@Composable
fun ItemRow(m: Material, onClick: () -> Unit) {
    val p = LocalPalette.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Row(
        Modifier.fillMaxWidth()
            .background(if (pressed) p.raised else Color.Transparent)
            .clickable(src, null, onClick = onClick)
            .heightIn(min = 70.dp)
            .padding(start = 24.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)).background(m.kind.color()),
            contentAlignment = Alignment.Center
        ) { Icon(painterResource(m.kind.iconRes()), null, tint = Color.White, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (m.isNew) NewDot()
                Text(m.title, color = p.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(m.subtitle(), color = p.secondary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Text(m.kind.action(), color = Blue, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Blue, modifier = Modifier.size(18.dp))
    }
}

package org.adhkaar.app.ui.quran

import org.adhkaar.app.ui.components.digits
import org.adhkaar.app.ui.components.appLocale
import androidx.compose.foundation.Canvas
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import org.adhkaar.app.ui.components.Entrances
import org.adhkaar.app.ui.components.Haptics
import org.adhkaar.app.ui.components.LocalEntrances
import org.adhkaar.app.ui.components.entrance
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.adhkaar.app.data.quran.QuranSearch
import org.adhkaar.app.ui.components.glass
import org.adhkaar.app.ui.theme.Motion
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.adhkaar.app.R
import org.adhkaar.app.data.quran.GoalMath
import org.adhkaar.app.data.quran.Mushaf
import org.adhkaar.app.data.quran.Quran
import org.adhkaar.app.data.quran.QuranPlan
import org.adhkaar.app.data.quran.QuranStore
import org.adhkaar.app.ui.components.GlassCard
import org.adhkaar.app.ui.components.GlassIconButton
import org.adhkaar.app.ui.components.GlassSegmented
import org.adhkaar.app.ui.components.PrimaryButton
import org.adhkaar.app.ui.components.pressable
import org.adhkaar.app.ui.theme.LocalAura
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type
import org.adhkaar.app.ui.theme.UthmanicHafs
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The Qur'an tab: the page today's reading opens on (with the goal on it), the last pages you
 * were on, the surahs of the day, then every surah, juz and hizb, and what you saved. The search
 * button turns the header into a search field, and the list into what it finds.
 *
 * [onRead] opens the reader on a page: `counting` for the day's reading (the page card, al-Kahf,
 * al-Mulk), so its pages count from the first; from a list or a search the reader is looking
 * something up, until the reading shows otherwise. `ayah` is one to light up when it opens.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun QuranScreen(
    onRead: (page: Int, counting: Boolean, ayah: Int?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGoal: () -> Unit,
    initialQuery: String? = null,
    onOpenHifz: () -> Unit = {},
) {
    val context = LocalContext.current
    val mushaf = remember { Mushaf.get(context) }
    val store = remember { QuranStore.get(context) }
    val settings by store.settings.collectAsState()
    val lastPage by store.lastPage.collectAsState()
    val log by store.log.collectAsState()
    val pass by store.pass.collectAsState()
    val saved by store.saved.collectAsState()
    val recent by store.recent.collectAsState()
    val today = LocalDate.now()
    val readingGoal by store.goal.collectAsState()
    val start = QuranPlan.startPage(settings, lastPage, pass, today, readingGoal, log) { mushaf.pagesOfSurah(it) }
    val accent = LocalAura.current.accent
    var browse by rememberSaveable { mutableIntStateOf(0) }

    // Search: null when not searching.
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var results by remember { mutableStateOf<QuranSearch.Results?>(null) }
    LaunchedEffect(query) {
        val q = query?.trim().orEmpty()
        if (q.isEmpty()) {
            results = null
            return@LaunchedEffect
        }
        delay(160)
        results = withContext(Dispatchers.Default) { QuranSearch.get(context).search(q) }
    }
    BackHandler(query != null) { query = null }
    val listState = rememberLazyListState()
    LaunchedEffect(query == null) { listState.scrollToItem(0) }
    // Each new set of results settles in, card after card.
    val entrances = remember(results) { Entrances() }
    val keyboard = LocalSoftwareKeyboardController.current

    LazyColumn(
        state = listState,
        // While searching, a tap on the empty space puts the keyboard away, or (nothing typed) closes the search.
        modifier = if (query == null) Modifier else Modifier.pointerInput(query.isNullOrBlank()) {
            detectTapGestures { if (query.isNullOrBlank()) query = null else keyboard?.hide() }
        },
        contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, bottom = Space.tabBarClearance),
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        item(key = "header") {
            Column(Modifier.statusBarsPadding().padding(top = Space.xl)) {
                // The title and the two buttons step aside while searching, and the bar rises into their place.
                AnimatedVisibility(
                    query == null,
                    enter = expandVertically(Motion.move(), expandFrom = Alignment.Top) + fadeIn(tween(260, delayMillis = 80)),
                    exit = shrinkVertically(Motion.move(), shrinkTowards = Alignment.Top) + fadeOut(tween(140)),
                ) {
                    Row(Modifier.fillMaxWidth().padding(bottom = Space.m), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.quran_title), style = Type.displayL)
                            Text(stringResource(R.string.quran_subtitle), style = Type.bodyM, maxLines = 1)
                        }
                        GlassIconButton(Icons.Rounded.Flag, stringResource(R.string.reading_title), onClick = onOpenGoal)
                        GlassIconButton(Icons.Rounded.Tune, stringResource(R.string.quran_settings), onClick = onOpenSettings)
                    }
                }
                SearchBar(query, onQuery = { query = it }, onOpen = { query = "" }, onClose = { query = null })
            }
        }

        if (query != null) {
            searchResults(query!!, results, mushaf, accent, recent, entrances, onTry = { query = it }) { page, ayah -> onRead(page, false, ayah) }
            return@LazyColumn
        }

        // The page the reading opens on, as it is in the mushaf, with the goal on it.
        item(key = "today") {
            val status = GoalMath.status(readingGoal, log, today)
            TodayPage(start, readingGoal, status, onRead = { onRead(start, true, null) })
            // The leaves beneath the page hang 12dp below it.
            Spacer(Modifier.height(12.dp))
        }

        // Memorisation: what it asks of today, or how to begin.
        item(key = "hifz") { HifzEntry(onOpen = onOpenHifz) }

        // The last pages you were on: a lookup, or a reading left half done.
        val recentPages = recent.filter { it != start }.take(4)
        if (recentPages.isNotEmpty()) item(key = "recent") {
            RecentStrip(recentPages) { p -> onRead(p, false, null) }
        }

        // Every surah, juz or hizb, and what you saved.
        item(key = "browse") {
            Spacer(Modifier.height(Space.s))
            val tabs = listOf(R.string.quran_surahs, R.string.quran_juz, R.string.portion_hizb) + (if (saved.isNotEmpty()) listOf(R.string.quran_saved) else emptyList())
            if (browse >= tabs.size) browse = 0
            GlassSegmented(tabs.map { stringResource(it) }, browse) { browse = it }
        }
        when (browse) {
            0 -> items(114, key = { "s$it" }) { i ->
                SurahRow(i + 1, mushaf.pageOfSurah(i + 1), accent) { onRead(mushaf.pageOfSurah(i + 1), false, null) }
            }
            1 -> items(10, key = { "j$it" }) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                    (1..3).forEach { col ->
                        val juz = row * 3 + col
                        val pages = mushaf.pagesOfJuz(juz)
                        PartCard(stringResource(R.string.quran_juz_n, juz), pages.first, pages.count { it in pass } / pages.count().toFloat(), accent, Modifier.weight(1f)) {
                            onRead(pages.first, false, null)
                        }
                    }
                }
            }
            2 -> items(20, key = { "h$it" }) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                    (1..3).forEach { col ->
                        val hizb = row * 3 + col
                        val pages = mushaf.pagesOfHizb(hizb)
                        PartCard(stringResource(R.string.portion_hizb_n, hizb), pages.first, pages.count { it in pass } / pages.count().toFloat(), accent, Modifier.weight(1f)) {
                            onRead(pages.first, false, null)
                        }
                    }
                }
            }
            // What you saved, under each surah's name, in the order of the mushaf.
            else -> saved.sorted().groupBy { Quran.ref(it).first }.forEach { (surah, ayahs) ->
                item(key = "savedSurah$surah") {
                    Row(Modifier.padding(top = Space.s, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(Quran.latinNames[surah - 1], style = Type.label, modifier = Modifier.weight(1f))
                        Text(Quran.arabicNames[surah - 1], style = Type.bodyM.copy(fontFamily = UthmanicHafs, fontSize = 18.sp, color = Nur.textSecondary))
                    }
                }
                items(ayahs, key = { "saved$it" }) { ayah ->
                    SavedCard(ayah, mushaf, accent) { onRead(mushaf.pageOfAyah(ayah), false, ayah) }
                }
            }
        }
    }
}

/**
 * An ayah you saved, laid out as an ayah found in search: where it is, the Arabic as in the mushaf
 * (right to left), and its meaning, each starting from the same edge as the rest of the page.
 */
@Composable
private fun SavedCard(ayah: Int, mushaf: Mushaf, accent: Color, onClick: () -> Unit) {
    val (s, a) = Quran.ref(ayah)
    val context = LocalContext.current
    GlassCard(Modifier.fillMaxWidth(), radius = 20.dp, padding = PaddingValues(horizontal = 18.dp, vertical = 16.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "$s:$a",
                style = Type.caption.copy(color = accent, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                modifier = Modifier.clip(RoundedCornerShape(50)).background(accent.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 3.dp),
            )
            Spacer(Modifier.width(Space.s))
            Text(stringResource(R.string.quran_page_n, mushaf.pageOfAyah(ayah)), style = Type.caption, maxLines = 1, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.Bookmark, null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(Space.m))
        Text(
            cardText(mushaf.ayahs[ayah]),
            style = Type.bodyL.copy(fontFamily = UthmanicHafs, fontSize = 22.sp, lineHeight = 40.sp, color = Nur.textPrimary, textDirection = TextDirection.Rtl),
            maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Space.s))
        val meaning = remember(ayah) { QuranSearch.meaning(context, ayah) }
        Text(meaning, style = Type.bodyM.copy(color = Nur.textTertiary), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

/**
 * The search bar, the width of the page. Closed, it's a quiet way in; tapped, the title steps
 * aside, the bar rises to the top and the keyboard comes up. The magnifier turns into a back
 * arrow, the way out (as are the phone's back, and a tap on the empty space below).
 */
@Composable
private fun SearchBar(query: String?, onQuery: (String) -> Unit, onOpen: () -> Unit, onClose: () -> Unit) {
    val searching = query != null
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val accent = LocalAura.current.accent
    val view = LocalView.current
    LaunchedEffect(searching) { if (searching) focus.requestFocus() }
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .then(if (searching) Modifier else Modifier.pressable(haptic = true, shape = shape, onClick = onOpen))
            .glass(shape, level = if (searching) 2 else 1)
            .padding(start = 6.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The magnifier, or (searching) the way back.
        Box(
            Modifier.size(40.dp).clip(CircleShape).then(
                if (searching) Modifier.pressable(onClick = {
                    keyboard?.hide()
                    Haptics.tap(view)
                    onClose()
                }) else Modifier,
            ),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                searching,
                transitionSpec = { (fadeIn(tween(180)) + scaleIn(initialScale = 0.6f)).togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.6f)) },
                label = "searchIcon",
            ) { on ->
                Icon(
                    if (on) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Search,
                    stringResource(if (on) R.string.quran_search_close else R.string.quran_search),
                    tint = if (on) Nur.textPrimary else Nur.textTertiary, modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Box(Modifier.weight(1f)) {
            if (query.isNullOrEmpty()) {
                Text(
                    stringResource(if (searching) R.string.quran_search_hint else R.string.quran_search_prompt),
                    style = Type.bodyL.copy(color = if (searching) Nur.textDisabled else Nur.textTertiary), maxLines = 1,
                )
            }
            if (searching) {
                BasicTextField(
                    query.orEmpty(), onQuery, singleLine = true,
                    textStyle = Type.bodyL.copy(color = Nur.textPrimary),
                    cursorBrush = SolidColor(accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
        }
        AnimatedVisibility(!query.isNullOrEmpty(), enter = fadeIn() + scaleIn(initialScale = 0.6f), exit = fadeOut() + scaleOut(targetScale = 0.6f)) {
            Box(Modifier.size(40.dp).clip(CircleShape).pressable(onClick = { onQuery("") }), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, stringResource(R.string.quran_search_clear), tint = Nur.textSecondary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** What the search found: places to go straight to, surahs, then ayahs in both scripts, the words lit. */
private fun androidx.compose.foundation.lazy.LazyListScope.searchResults(
    query: String,
    results: QuranSearch.Results?,
    mushaf: Mushaf,
    accent: Color,
    recent: List<Int>,
    entrances: Entrances,
    onTry: (String) -> Unit,
    onOpen: (page: Int, ayah: Int?) -> Unit,
) {
    if (query.isBlank() || results == null) {
        // Nothing typed yet: a few things to try, each a tap, and the pages you were on.
        item(key = "try") {
            Column(Modifier.padding(top = Space.s)) {
                SectionTitle(stringResource(R.string.quran_search_try))
                Spacer(Modifier.height(Space.s))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    listOf("Al-Kahf", "2:255", "Yasin", "Juz 30", "Page 1", "mercy", "الرحمن").forEach { t ->
                        TryChip(t) { onTry(t) }
                    }
                }
            }
        }
        if (recent.isNotEmpty()) item(key = "srecent") { RecentStrip(recent.take(4)) { p -> onOpen(p, null) } }
        return
    }
    if (results.isEmpty) {
        item(key = "none") {
            Column(Modifier.fillMaxWidth().padding(top = Space.xxl), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(64.dp).glass(CircleShape, level = 2), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Search, null, tint = Nur.textTertiary, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.height(Space.l))
                Text(stringResource(R.string.quran_search_none, query.trim()), style = Type.titleM, textAlign = TextAlign.Center)
                Spacer(Modifier.height(Space.s))
                Text(stringResource(R.string.quran_search_tips), style = Type.bodyM, textAlign = TextAlign.Center)
            }
        }
        return
    }
    results.places.forEachIndexed { i, place ->
        item(key = "place$i$place") {
            CompositionLocalProvider(LocalEntrances provides entrances) {
                PlaceCard(place, mushaf, accent, Modifier.animateItem(), onOpen)
            }
        }
    }
    if (results.surahs.isNotEmpty()) {
        item(key = "ssurahs") { SectionTitle(stringResource(R.string.quran_search_surahs)) }
        items(results.surahs, key = { "ss$it" }) { s ->
            CompositionLocalProvider(LocalEntrances provides entrances) {
                SurahCard(s, mushaf, accent, Modifier.animateItem()) { onOpen(mushaf.pageOfSurah(s), null) }
            }
        }
    }
    if (results.ayahs.isNotEmpty()) {
        item(key = "sayahs") { SectionTitle(pluralStringResource(R.plurals.quran_search_ayahs, results.total, results.total)) }
        items(results.ayahs, key = { "sa${it.index}" }) { found ->
            CompositionLocalProvider(LocalEntrances provides entrances) {
                FoundCard(found, mushaf, accent, Modifier.animateItem()) { onOpen(mushaf.pageOfAyah(found.index), found.index) }
            }
        }
        if (results.total > results.ayahs.size) item(key = "capped") {
            Text(stringResource(R.string.quran_search_capped, results.ayahs.size), style = Type.caption, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = Space.s))
        }
    }
}

/** Something to try searching for, filled in with a tap. */
@Composable
private fun TryChip(text: String, onClick: () -> Unit) {
    val arabic = text.any { it in '؀'..'ۿ' }
    Box(
        Modifier.height(40.dp).pressable(haptic = true, shape = RoundedCornerShape(50), onClick = onClick)
            .glass(RoundedCornerShape(50), level = 1).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = if (arabic) Type.bodyL.copy(fontFamily = UthmanicHafs, fontSize = 18.sp, color = Nur.textPrimary) else Type.label.copy(color = Nur.textPrimary))
    }
}

/** A place to go straight to: an ayah by its reference (with its opening words), a page, a juz. */
@Composable
private fun PlaceCard(place: QuranSearch.Place, mushaf: Mushaf, accent: Color, modifier: Modifier, onOpen: (page: Int, ayah: Int?) -> Unit) {
    val (title, page, ayah) = when (place) {
        is QuranSearch.Place.Ayah -> Quran.ref(place.index).let { (s, a) ->
            Triple(stringResource(R.string.quran_search_ayah, Quran.latinNames[s - 1], s, a), mushaf.pageOfAyah(place.index), place.index)
        }
        is QuranSearch.Place.Page -> Triple(
            stringResource(R.string.quran_page_of, place.page, Quran.latinNames[mushaf.surahsOfPage(place.page).last() - 1]), place.page, null,
        )
        is QuranSearch.Place.Juz -> Triple(
            stringResource(R.string.quran_juz_n, place.juz) + " · " + stringResource(R.string.quran_page_n, mushaf.pageOfJuz(place.juz)), mushaf.pageOfJuz(place.juz), null,
        )
    }
    GlassCard(modifier.fillMaxWidth(), radius = 20.dp, level = 2, padding = PaddingValues(horizontal = 18.dp, vertical = 16.dp), onClick = { onOpen(page, ayah) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.quran_search_go), style = Type.overline.copy(color = accent))
                Spacer(Modifier.height(2.dp))
                Text(title, style = Type.titleM)
            }
            Box(Modifier.size(40.dp).clip(CircleShape).background(accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = accent, modifier = Modifier.size(20.dp))
            }
        }
        if (ayah != null) {
            Spacer(Modifier.height(Space.m))
            Text(
                cardText(mushaf.ayahs[ayah]),
                style = Type.bodyL.copy(fontFamily = UthmanicHafs, fontSize = 22.sp, lineHeight = 40.sp, color = Nur.textPrimary, textDirection = TextDirection.Rtl),
                maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(),
            )
            val meaning = QuranSearch.meaning(LocalContext.current, ayah)
            Spacer(Modifier.height(6.dp))
            Text(meaning, style = Type.bodyM.copy(color = Nur.textTertiary), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}

/** A surah found: its number, names, and size; a tap opens it. */
@Composable
private fun SurahCard(surah: Int, mushaf: Mushaf, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    GlassCard(modifier.fillMaxWidth(), radius = 20.dp, padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NumberBadge("$surah", accent)
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f)) {
                Text(Quran.latinNames[surah - 1], style = Type.titleM)
                Text(stringResource(R.string.quran_surah_meta, Quran.ayahCounts[surah - 1], mushaf.pageOfSurah(surah)), style = Type.caption)
            }
            Text(Quran.arabicNames[surah - 1], style = Type.arabicAccent.copy(fontFamily = UthmanicHafs, fontSize = 24.sp, color = Nur.textPrimary))
        }
    }
}

@Composable
private fun NumberBadge(text: String, accent: Color) {
    Box(Modifier.size(40.dp).background(accent.copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) {
        Text(text, style = Type.caption.copy(color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
    }
}

/**
 * An ayah found, in both scripts: where it is, the Arabic, then the meaning. Whichever was
 * searched has its words lit; the other is there to read it by.
 */
@Composable
private fun FoundCard(found: QuranSearch.Found, mushaf: Mushaf, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    val (s, a) = Quran.ref(found.index)
    val lit = SpanStyle(color = accent, background = accent.copy(alpha = 0.14f), fontWeight = FontWeight.SemiBold)
    val context = LocalContext.current
    GlassCard(modifier.fillMaxWidth(), radius = 20.dp, padding = PaddingValues(horizontal = 18.dp, vertical = 16.dp), onClick = onClick) {
        // Where: the reference as a small tag, the surah and page beside it.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "$s:$a",
                style = Type.caption.copy(color = accent, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                modifier = Modifier.clip(RoundedCornerShape(50)).background(accent.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 3.dp),
            )
            Spacer(Modifier.width(Space.s))
            Text(
                Quran.latinNames[s - 1] + " · " + stringResource(R.string.quran_page_n, mushaf.pageOfAyah(found.index)),
                style = Type.caption, maxLines = 1, modifier = Modifier.weight(1f),
            )
            Text(Quran.arabicNames[s - 1], style = Type.bodyM.copy(fontFamily = UthmanicHafs, fontSize = 16.sp, color = Nur.textTertiary))
        }
        Spacer(Modifier.height(Space.m))
        // The Arabic.
        val arabic = if (found.arabic) buildAnnotatedString {
            found.words.forEachIndexed { i, w ->
                // Words lit together are lit as one, the space between them too.
                if (i > 0) { if (i in found.hit && i - 1 in found.hit) withStyle(lit) { append(' ') } else append(' ') }
                if (i in found.hit) withStyle(lit) { append(w) } else append(w)
            }
            if (found.cut) append(" …")
        } else androidx.compose.ui.text.AnnotatedString(cardText(mushaf.ayahs[found.index]))
        Text(
            arabic,
            style = Type.bodyL.copy(
                fontFamily = UthmanicHafs, fontSize = 22.sp, lineHeight = 40.sp, textDirection = TextDirection.Rtl,
                color = if (found.arabic) Nur.textPrimary else Nur.textSecondary,
            ),
            maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Space.s))
        // The meaning.
        if (found.arabic) {
            val meaning = remember(found.index) { QuranSearch.meaning(context, found.index) }
            Text(meaning, style = Type.bodyM.copy(color = Nur.textTertiary), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        } else {
            val text = buildAnnotatedString {
                if (found.cut && found.range.first > 0) append("…")
                append(found.text.substring(0, found.range.first))
                withStyle(lit) { append(found.text.substring(found.range.first, found.range.last + 1)) }
                append(found.text.substring(found.range.last + 1))
                if (found.cut) append("…")
            }
            Text(text, style = Type.bodyM.copy(color = Nur.textPrimary), maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}

/**
 * The pages you were on lately, as glass tiles in a row that scrolls: the surah in its script and
 * by name with the page, and a ring for how much of that page's time is already spent (full, with
 * a tick, once it's read), so a page left half-read shows where it stands.
 */
@Composable
private fun RecentStrip(pages: List<Int>, onOpen: (Int) -> Unit) {
    val context = LocalContext.current
    val store = remember { QuranStore.get(context) }
    val settings by store.settings.collectAsState()
    val log by store.log.collectAsState()
    val mushaf = remember { Mushaf.get(context) }
    val today = LocalDate.now()
    Column {
        SectionTitle(stringResource(R.string.quran_recent))
        Spacer(Modifier.height(Space.s))
        // Two share the width; more scroll, the last one peeking in from the edge.
        val fits = pages.size <= 2
        Row(
            Modifier.fillMaxWidth().then(if (fits) Modifier else Modifier.horizontalScroll(rememberScrollState())),
            horizontalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            pages.forEach { page ->
                val read = "$today|$page" in log
                val spent = if (read) 1f else (store.secondsOn(page, today) / settings.secondsPerPage.toFloat()).coerceIn(0f, 1f)
                RecentTile(page, mushaf, read, spent, if (fits) Modifier.weight(1f) else Modifier.width(184.dp)) { onOpen(page) }
            }
        }
    }
}

@Composable
private fun RecentTile(page: Int, mushaf: Mushaf, read: Boolean, spent: Float, modifier: Modifier, onClick: () -> Unit) {
    val surah = mushaf.surahsOfPage(page).last()
    val accent = LocalAura.current.accent
    // The ring fills to what's spent as the tile settles in.
    val fill = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(spent) { fill.animateTo(spent, tween(900, delayMillis = 200, easing = Motion.emphasized)) }
    GlassCard(modifier, radius = 20.dp, padding = PaddingValues(start = 10.dp, end = 14.dp, top = 10.dp, bottom = 10.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.matchParentSize()) {
                    val stroke = 3.dp.toPx()
                    val box = Size(size.width - stroke, size.height - stroke)
                    val at = Offset(stroke / 2, stroke / 2)
                    drawArc(Color.White.copy(alpha = 0.10f), 0f, 360f, false, at, box, style = Stroke(stroke))
                    if (fill.value > 0f) drawArc(accent, -90f, 360f * fill.value, false, at, box, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Icon(
                    if (read) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.MenuBook, null,
                    tint = if (read || spent > 0f) accent else Nur.textTertiary, modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    Quran.arabicNames[surah - 1],
                    style = Type.bodyL.copy(fontFamily = UthmanicHafs, fontSize = 17.sp, lineHeight = 22.sp, color = Nur.textSecondary),
                    maxLines = 1,
                )
                Text(Quran.latinNames[surah - 1], style = Type.label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(stringResource(R.string.quran_page_n, page), style = Type.caption, maxLines = 1)
            }
        }
    }
}

/** A juz or hizb in the grid: its name, where it begins, and how much of it this pass has read. */
@Composable
private fun PartCard(title: String, page: Int, read: Float, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    GlassCard(modifier, radius = 18.dp, padding = PaddingValues(Space.m), onClick = onClick) {
        Text(title, style = Type.label, maxLines = 1)
        Text(stringResource(R.string.quran_page_n, page), style = Type.caption)
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(50))) {
            Box(Modifier.fillMaxWidth(read.coerceIn(0f, 1f)).height(3.dp).background(accent, RoundedCornerShape(50)))
        }
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(text, style = Type.overline, modifier = Modifier.padding(top = Space.m))
}

@Composable
private fun SurahRow(surah: Int, page: Int, accent: Color, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(onClick = onClick)
            .padding(vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).background(accent.copy(alpha = 0.12f), CircleShape), contentAlignment = Alignment.Center) {
            Text(digits(surah), style = Type.caption.copy(color = accent, fontSize = 13.sp))
        }
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
            Text(Quran.latinNames[surah - 1], style = Type.label)
            Text(stringResource(R.string.quran_surah_meta, Quran.ayahCounts[surah - 1], page), style = Type.caption)
        }
        Text(Quran.arabicNames[surah - 1], style = Type.arabicAccent.copy(fontFamily = UthmanicHafs, fontSize = 20.sp, color = Nur.textSecondary))
    }
}

/** The thirty juz as one bar, each filled by how much of it this pass has read. */
@Composable
internal fun JuzBar(pass: Set<Int>, mushaf: Mushaf, accent: Color) {
    val fills = remember(pass) {
        (1..30).map { j ->
            val from = mushaf.pageOfJuz(j)
            val to = if (j == 30) Quran.PAGES else mushaf.pageOfJuz(j + 1) - 1
            (from..to).count { it in pass } / (to - from + 1f)
        }
    }
    Canvas(Modifier.fillMaxWidth().height(10.dp)) {
        val gap = 2.dp.toPx()
        val w = (size.width - gap * 29) / 30
        fills.forEachIndexed { i, f ->
            val x = size.width - (i + 1) * w - i * gap
            drawRoundRect(Color.White.copy(alpha = 0.08f), Offset(x, 0f), Size(w, size.height), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
            if (f > 0f) drawRoundRect(accent.copy(alpha = 0.35f + 0.65f * f), Offset(x, 0f), Size(w, size.height), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
        }
    }
}

/** A ring filled to [fraction], with [content] in the middle. */
@Composable
fun ProgressRing(fraction: Float, color: Color, modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = 6.dp.toPx()
            val box = Size(size.width - stroke, size.height - stroke)
            val at = Offset(stroke / 2, stroke / 2)
            drawArc(Color.White.copy(alpha = 0.08f), 0f, 360f, false, at, box, style = Stroke(stroke))
            drawArc(color, -90f, 360f * fraction.coerceIn(0f, 1f), false, at, box, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        content()
    }
}

/**
 * An ayah's words as a card shows them: without the mushaf's quarter-hizb mark (۞), which belongs
 * to the page, not to a line lifted from it.
 */
private fun cardText(words: List<String>): String = words.filter { it.trim() != "۞" }.joinToString(" ") { it.replace("۞", "").trim() }

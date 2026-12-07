package com.tvmate.app

import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tvmate.app.atv.AtvKey
import com.tvmate.app.atv.AtvState
import com.tvmate.shared.data.CHANNEL_LIST_LIMIT
import com.tvmate.shared.data.ChannelFolders
import com.tvmate.shared.data.MediaRef
import com.tvmate.shared.data.db.FavoriteEntity
import com.tvmate.shared.data.db.RecentEntity
import com.tvmate.shared.link.TvStatus
import com.tvmate.shared.ui.*

// ------------------------------------------------------------------ shared bits

@Composable
fun ScreenHeader(title: String, subtitle: String? = null, trailing: @Composable () -> Unit = {}) {
    // One height for every tab, with or without a subtitle or button.
    Row(Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title.uppercase(), style = MaterialTheme.typography.headlineLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.labelMedium, color = TvMateColors.Mute, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

private fun FavoriteEntity.toRef() = MediaRef(if (kind == "tv") MediaRef.Kind.TV else MediaRef.Kind.RADIO, itemId, name, subtitle, logoUrl, streamUrl)
private fun RecentEntity.toRef() = MediaRef(if (kind == "tv") MediaRef.Kind.TV else MediaRef.Kind.RADIO, itemId, name, subtitle, logoUrl, streamUrl)

// ------------------------------------------------------------------ Remote

/** The whole remote fits on one screen: the D-pad takes whatever height is left, nothing scrolls. */
@Composable
fun RemoteScreen(vm: PhoneViewModel) {
    val status by vm.link.status.collectAsState()
    val paired by vm.link.paired.collectAsState()
    val state by vm.tvState.collectAsState()
    val atvState by vm.atv.state.collectAsState()
    val atvVolume by vm.atv.volume.collectAsState()
    val volume = atvVolume?.let { if (it.max > 0) it.level * 100 / it.max else 0 } ?: (state?.volumePercent ?: 0)
    val connected = status == LinkStatus.Connected || atvState == AtvState.Ready

    val view = LocalView.current
    // A small tick under the finger for every key.
    fun press(action: () -> Unit): () -> Unit = { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); action() }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ScreenHeader("Remote", paired?.name) {
            when {
                paired == null -> Led("No TV", Color(0xFF8D8A82))
                connected -> Led("Connected", TvMateColors.Locked)
                status == LinkStatus.Connecting -> Led("Connecting…")
                else -> Led("Offline", TvMateColors.Fault)
            }
        }
        if (paired == null || !connected) {
            Row(Modifier.fillMaxWidth().raised().padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (paired == null) "Pair your TV to use the remote" else "Looking for your TV…",
                    Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = TvMateColors.Ink2,
                )
                Chip("Find TV", icon = Ic.TvMinimal) { vm.showFindTv.value = true }
            }
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().raised(RoundedCornerShape(28.dp)).padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                RoundIcon(Ic.Power, press { vm.systemKey(AtvKey.POWER) }, size = 50.dp, container = TvMateColors.Ink, tint = TvMateColors.Orange, description = "Power")
                RoundIcon(Ic.Input, press { vm.systemKey(AtvKey.TV_INPUT) }, size = 50.dp, container = TvMateColors.Face, description = "Input")
                RoundIcon(Ic.VolumeOff, press { vm.mute() }, size = 50.dp, container = TvMateColors.Face, description = "Mute")
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                DPad(minOf(maxWidth, maxHeight, 250.dp), vm, ::press)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KeyButton("Back", Ic.Back, Modifier.weight(1f), press { vm.key(KeyEvent.KEYCODE_BACK) })
                KeyButton("Home", Ic.Home, Modifier.weight(1f), press { vm.systemKey(AtvKey.HOME) })
                KeyButton("Menu", Ic.Menu, Modifier.weight(1f), press { vm.systemKey(AtvKey.MENU) })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Rocker("$volume", "VOL", Ic.Plus, Ic.Minus, press { vm.volumeStep(1) }, press { vm.volumeStep(-1) })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    RoundIcon(Ic.SkipBack, press { vm.systemKey(AtvKey.MEDIA_PREVIOUS) }, size = 42.dp, container = TvMateColors.Face, description = "Previous")
                    RoundIcon(Ic.Play, press { vm.systemKey(AtvKey.MEDIA_PLAY_PAUSE) }, size = 58.dp, container = TvMateColors.Ink, tint = Color.White, description = "Play or pause")
                    RoundIcon(Ic.SkipForward, press { vm.systemKey(AtvKey.MEDIA_NEXT) }, size = 42.dp, container = TvMateColors.Face, description = "Next")
                }
                Rocker("CH", "CHANNEL", Ic.Up, Ic.Down, press { vm.systemKey(AtvKey.CHANNEL_UP) }, press { vm.systemKey(AtvKey.CHANNEL_DOWN) })
            }
        }
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun DPad(size: Dp, vm: PhoneViewModel, press: (() -> Unit) -> () -> Unit) {
    val button = size * 0.24f
    val edge = size * 0.035f
    @Composable
    fun arrow(icon: Int, code: Int, label: String, modifier: Modifier) =
        RoundIcon(icon, press { vm.key(code) }, modifier, size = button, container = Color.Transparent, description = label)
    Box(Modifier.size(size).sunken(CircleShape), contentAlignment = Alignment.Center) {
        arrow(Ic.Up, KeyEvent.KEYCODE_DPAD_UP, "Up", Modifier.align(Alignment.TopCenter).padding(top = edge))
        arrow(Ic.Down, KeyEvent.KEYCODE_DPAD_DOWN, "Down", Modifier.align(Alignment.BottomCenter).padding(bottom = edge))
        arrow(Ic.Left, KeyEvent.KEYCODE_DPAD_LEFT, "Left", Modifier.align(Alignment.CenterStart).padding(start = edge))
        arrow(Ic.Right, KeyEvent.KEYCODE_DPAD_RIGHT, "Right", Modifier.align(Alignment.CenterEnd).padding(end = edge))
        val source = remember { MutableInteractionSource() }
        Box(
            Modifier.size(size * 0.42f).bounce(source, pressScale = 0.9f).raised(CircleShape, TvMateColors.Orange)
                .background(Brush.verticalGradient(listOf(TvMateColors.Orange, TvMateColors.OrangeDark)), CircleShape)
                .clip(CircleShape).clickable(source, LocalIndication.current, onClick = press { vm.key(KeyEvent.KEYCODE_DPAD_CENTER) }),
            contentAlignment = Alignment.Center,
        ) { Text("OK", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp), color = Color.White) }
    }
}

/** A tall two-way key, like the volume and channel keys on a real remote. */
@Composable
private fun Rocker(value: String, label: String, upIcon: Int, downIcon: Int, onUp: () -> Unit, onDown: () -> Unit) {
    Column(
        Modifier.width(62.dp).sunken(RoundedCornerShape(31.dp)).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RoundIcon(upIcon, onUp, size = 44.dp, description = "$label up")
        Text(value, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 4.dp))
        Text(label.take(3), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TvMateColors.Mute, modifier = Modifier.padding(bottom = 4.dp))
        RoundIcon(downIcon, onDown, size = 44.dp, description = "$label down")
    }
}

@Composable
private fun KeyButton(text: String, icon: Int, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val source = remember { MutableInteractionSource() }
    Row(
        modifier.bounce(source).raised(shape, TvMateColors.Face).focusRing(shape).clip(shape)
            .clickable(source, LocalIndication.current, onClick = onClick).padding(vertical = 13.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        LIcon(icon, Modifier.size(17.dp), TvMateColors.Ink)
        Spacer(Modifier.width(7.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = TvMateColors.Ink)
    }
}

// ------------------------------------------------------------------ Live TV

@Composable
fun LiveTvScreen(vm: PhoneViewModel) {
    val count by vm.channelCount.collectAsState()
    val folder by vm.tvFolder.collectAsState()
    val showAll by vm.tvShowAll.collectAsState()
    val query by vm.tvQuery.collectAsState()
    val status by vm.catalogStatus.collectAsState()
    val open = folder

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ScreenHeader(
            open?.name ?: "Live TV",
            open?.caption ?: if (count == 0) status.ifBlank { "Loading channel list…" } else "$count channels",
        ) {
            if (open != null) RoundIcon(Ic.ArrowLeft, { vm.openFolder(null) }, description = "Back to folders")
            else RoundIcon(Ic.Refresh, { vm.refreshCatalog(true) }, description = "Refresh channel list")
        }
        if (count == 0) {
            Text("The channel list downloads the first time you open TVMate. It takes about a minute.", style = MaterialTheme.typography.bodyMedium, color = TvMateColors.Mute)
        }
        if (open == null) Segmented(listOf("Folders", "All channels"), if (showAll) 1 else 0, { vm.tvQuery.value = ""; vm.tvShowAll.value = it == 1 })
        if (open == null && !showAll) {
            FolderGrid(vm)
        } else {
            SearchField(query, { vm.tvQuery.value = it }, if (open == null) "Search channels" else "Search in ${open.name}")
            if (open == null) FilterChips(vm)
            ChannelList(vm)
        }
    }
}

@Composable
private fun FolderGrid(vm: PhoneViewModel) {
    val counts by vm.folderCounts.collectAsState()
    LazyVerticalGrid(
        GridCells.Fixed(2),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 12.dp),
    ) {
        items(ChannelFolders.all.size, key = { ChannelFolders.all[it].id }) { i ->
            val f = ChannelFolders.all[i]
            FolderCard(f.name, f.caption, counts[f.id], folderIcon(f.id)) { vm.openFolder(f) }
        }
    }
}

@Composable
private fun FilterChips(vm: PhoneViewModel) {
    val selection by vm.selection.collectAsState()
    val countries by vm.countries.collectAsState()
    val categories by vm.categories.collectAsState()
    val languages by vm.languages.collectAsState()
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Chip(filterLabel(selection.languages, "Language", "languages") { c -> languages.firstOrNull { it.code == c }?.name }, icon = Ic.Languages, selected = selection.languages.isNotEmpty()) {
                vm.picker.value = Picker("Language", languages.map { it.code to it.name }, selection.languages, true, ChannelFolders.pinnedLanguages, vm::setLanguages)
            }
        }
        item {
            Chip(filterLabel(selection.countries, "Country", "countries") { c -> countries.firstOrNull { it.code == c }?.name }, icon = Ic.Globe, selected = selection.countries.isNotEmpty()) {
                vm.picker.value = Picker("Country", countries.map { it.code to it.name }, selection.countries, true, ChannelFolders.pinnedCountries, vm::setCountries)
            }
        }
        item {
            Chip(filterLabel(selection.categories, "Category", "categories") { c -> categories.firstOrNull { it.id == c }?.name }, icon = Ic.Filter, selected = selection.categories.isNotEmpty()) {
                vm.picker.value = Picker("Category", categories.map { it.id to it.name }, selection.categories, true, onPick = vm::setCategories)
            }
        }
        if (!selection.isEmpty) item { Chip("Clear", icon = Ic.Close) { vm.clearSelection() } }
    }
}

@Composable
private fun ChannelList(vm: PhoneViewModel) {
    val channels by vm.channels.collectAsState()
    val favorites by vm.favoriteKeys.collectAsState()
    val list = channels ?: return
    if (list.isEmpty()) {
        Text("No channels match. Try a different search, or change the filters.", style = MaterialTheme.typography.bodyMedium, color = TvMateColors.Mute)
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
        items(list, key = { it.id }, contentType = { "channel" }) { c ->
            val ref = MediaRef(MediaRef.Kind.TV, c.id, c.name, c.country, c.logoUrl)
            MediaRow(
                title = c.name, logoUrl = c.logoUrl,
                subtitle = listOfNotNull(c.country, c.categories.split(",").firstOrNull()?.takeIf { it.isNotBlank() }).joinToString(" · "),
                tags = {
                    if (c.geoBlocked) Tag("Geo-blocked", TvMateColors.Fault, Ic.Ban)
                    if (c.not247) Tag("Not 24/7", TvMateColors.Amber, Ic.Clock)
                },
                trailing = {
                    if (ref.key in favorites) LIcon(Ic.Star, Modifier.size(18.dp), TvMateColors.Orange)
                    RoundIcon(Ic.Sliders, { vm.optionsFor.value = ref }, size = 34.dp, container = TvMateColors.Face, description = "Options")
                    PlayDot(dim = c.geoBlocked)
                },
                onLongClick = { vm.optionsFor.value = ref },
                onClick = { vm.playChannel(c) },
            )
        }
        if (list.size >= CHANNEL_LIST_LIMIT) item {
            Text("Showing the first $CHANNEL_LIST_LIMIT. Search to find the rest.", style = MaterialTheme.typography.labelSmall, color = TvMateColors.Mute)
        }
    }
}

// ------------------------------------------------------------------ Radio

@Composable
fun RadioScreen(vm: PhoneViewModel) {
    val stations by vm.stations.collectAsState()
    val query by vm.radioQuery.collectAsState()
    val tag by vm.radioTag.collectAsState()
    val country by vm.radioCountry.collectAsState()
    val loading by vm.radioLoading.collectAsState()
    val error by vm.radioError.collectAsState()
    val favorites by vm.favoriteKeys.collectAsState()
    val tv by vm.tvState.collectAsState()

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 12.dp),
    ) {
        item { ScreenHeader("Radio", if (loading) "Searching…" else "${stations.size} stations") }
        item {
            TunerDial(
                reading = if (tv?.kind == "radio") tv?.title.orEmpty() else "Tune in",
                caption = if (tv?.kind == "radio") "Playing on ${tv?.tvName}" else "Pick a station to play on your TV",
            )
        }
        item { SearchField(query, { vm.radioQuery.value = it }, "Search stations") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Chip(if (country.isEmpty()) "Country" else country, icon = Ic.Globe, selected = country.isNotEmpty()) { vm.openCountryPicker() } }
                items(vm.radioGenres) { t -> Chip(t.replaceFirstChar { it.uppercase() }, icon = Ic.Music, selected = t == tag) { vm.radioTag.value = if (t == tag) "" else t } }
            }
        }
        error?.let { message ->
            item { Alert("Radio Browser isn’t answering", message) }
            item { BigButton("Try again", { vm.retryRadio() }, icon = Ic.Refresh, style = ButtonStyle.Outline) }
        }
        items(stations, key = { it.stationuuid }, contentType = { "station" }) { s ->
            val ref = MediaRef(MediaRef.Kind.RADIO, s.stationuuid, s.name.trim(), null, s.favicon.ifBlank { null }, s.playUrl)
            val starred = ref.key in favorites
            MediaRow(
                title = s.name.trim(), logoUrl = s.favicon.ifBlank { null },
                subtitle = listOf(s.country.ifBlank { s.countrycode }, s.language).filter { it.isNotBlank() }.joinToString(" · "),
                modifier = Modifier.animateItem(),
                tags = { if (s.bitrate > 0) Tag("${s.bitrate}k") },
                trailing = {
                    RoundIcon(Ic.Star, { vm.toggleFavorite(ref) }, size = 34.dp, container = if (starred) TvMateColors.Orange else TvMateColors.Face, tint = if (starred) Color.White else TvMateColors.Ink, description = "Favorite")
                    PlayDot()
                },
                onClick = { vm.playStation(s) },
            )
        }
    }
}

// ------------------------------------------------------------------ Saved

@Composable
fun SavedScreen(vm: PhoneViewModel) {
    val favorites by vm.favorites.collectAsState()
    val recents by vm.recents.collectAsState()
    var seg by remember { mutableIntStateOf(0) }
    val refs = if (seg == 0) favorites.map { it.toRef() } else recents.map { it.toRef() }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ScreenHeader("Saved", "Quick access")
        Segmented(listOf("Favorites", "Recent"), seg, { seg = it })
        if (refs.isEmpty()) {
            HelpCard(if (seg == 0) "Long-press a channel, or tap the star on a station, to keep it here." else "Things you play on your TV show up here. The last 30 are kept.", icon = if (seg == 0) Ic.Star else Ic.History)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
            items(refs, key = { it.key }) { ref ->
                MediaRow(
                    title = ref.name, logoUrl = ref.logoUrl,
                    subtitle = (if (ref.kind == MediaRef.Kind.TV) "TV" else "Radio") + (ref.subtitle?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                    trailing = {
                        if (seg == 0) RoundIcon(Ic.Star, { vm.toggleFavorite(ref) }, size = 34.dp, container = TvMateColors.Face, tint = TvMateColors.Orange, description = "Remove from favorites")
                        PlayDot()
                    },
                    onLongClick = { if (ref.kind == MediaRef.Kind.TV) vm.optionsFor.value = ref },
                    onClick = { vm.playRef(ref, refs) },
                )
            }
        }
    }
}

// ------------------------------------------------------------------ Settings

private enum class Ask(val title: String, val body: String, val yes: String) {
    Adult("Show adult channels?", "These channels carry content meant for adults only and are not suitable for children. Turn this on only if you are 18 or older and nobody underage uses this phone.", "I am 18+, turn on"),
    Geo("Show geo-blocked channels?", "Most of these will not play in your country. The lists get longer and many channels will fail to start.", "Turn on"),
    Forget("Forget this TV?", "TVMate will stop controlling it. To connect again you enter the codes on the TV once more.", "Forget"),
}

@Composable
fun SettingsScreen(vm: PhoneViewModel) {
    val paired by vm.link.paired.collectAsState()
    val status by vm.link.status.collectAsState()
    val atvPaired by vm.atvPaired.collectAsState()
    val atvState by vm.atv.state.collectAsState()
    val filters by vm.filters.collectAsState()
    val hidden by vm.hiddenCount.collectAsState()
    val catalog by vm.catalogStatus.collectAsState()
    var ask by remember { mutableStateOf<Ask?>(null) }

    ask?.let { question ->
        AlertDialog(
            onDismissRequest = { ask = null },
            title = { Text(question.title, style = MaterialTheme.typography.headlineMedium) },
            text = { Text(question.body, style = MaterialTheme.typography.bodyLarge, color = TvMateColors.Ink2) },
            confirmButton = {
                TextButton({
                    when (question) { Ask.Adult -> vm.setShowNsfw(true); Ask.Geo -> vm.setShowGeo(true); Ask.Forget -> vm.forgetTv() }
                    ask = null
                }) { Text(question.yes, color = TvMateColors.Fault) }
            },
            dismissButton = { TextButton({ ask = null }) { Text("Cancel", color = TvMateColors.Ink) } },
            containerColor = TvMateColors.Panel,
        )
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item { ScreenHeader("Settings", "TV, channel list and data") }
        item { SectionLabel("Your TV") }
        item {
            SettingsGroup {
                val tv = paired
                if (tv == null) {
                    SettingRow(Ic.TvMinimal, "No TV paired", "Pair a TV to use the remote") { Chip("Pair") { vm.showFindTv.value = true } }
                } else {
                    val state = when {
                        status == LinkStatus.Connected -> "Connected"
                        status == LinkStatus.Connecting -> "Connecting…"
                        else -> "Offline"
                    }
                    SettingRow(Ic.TvMinimal, tv.name, "$state · ${tv.host}") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoundIcon(Ic.Refresh, { vm.showFindTv.value = true }, size = 38.dp, container = TvMateColors.Face, description = "Change TV")
                            RoundIcon(Ic.Trash, { ask = Ask.Forget }, size = 38.dp, container = TvMateColors.Face, tint = TvMateColors.Fault, description = "Forget this TV")
                        }
                    }
                    SettingRow(
                        Ic.Power, "Power & Home buttons",
                        when { !atvPaired -> "Not set up"; atvState == AtvState.Ready -> "Ready"; else -> "Reaching the TV…" },
                    ) { Chip(if (atvPaired) "Redo" else "Set up") { vm.startAtvPairing() } }
                }
            }
        }
        item { SectionLabel("Channel list") }
        item {
            SettingsGroup {
                SettingRow(Ic.Ban, "Show geo-blocked", "May not play in your country") { Toggle(filters.showGeoBlocked, { if (it) ask = Ask.Geo else vm.setShowGeo(false) }) }
                SettingRow(Ic.Clock, "Show not 24/7", "Channels that go off-air") { Toggle(filters.showNot247, vm::setShowNot247) }
                SettingRow(Ic.Shield, "Show adult channels", "For adults only") { Toggle(filters.showNsfw, { if (it) ask = Ask.Adult else vm.setShowNsfw(false) }) }
                SettingRow(Ic.EyeOff, "Hidden channels", "$hidden hidden by you") { if (hidden > 0) Chip("Show all") { vm.unhideAll() } }
            }
        }
        item { SectionLabel("Data") }
        item {
            SettingsGroup {
                SettingRow(Ic.Refresh, "Refresh channel list", catalog.ifBlank { "Refreshes itself once a day" }) { Chip("Refresh") { vm.refreshCatalog(true) } }
            }
        }
        item {
            Text(
                "TVMate carries no channels of its own. It lists public streams from iptv-org and Radio Browser. Takedown requests: takedown@example.com",
                style = MaterialTheme.typography.labelSmall, color = TvMateColors.Mute, modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().raised(RoundedCornerShape(16.dp)), content = content)
}

@Composable
private fun SettingRow(icon: Int, title: String, caption: String, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LIcon(icon, Modifier.size(19.dp), TvMateColors.Ink2)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp))
            Text(caption, style = MaterialTheme.typography.labelSmall, color = TvMateColors.Mute)
        }
        trailing()
    }
}

// ------------------------------------------------------------------ Now playing

@Composable
fun NowPlayingScreen(vm: PhoneViewModel) {
    val state by vm.tvState.collectAsState()
    val favorites by vm.favoriteKeys.collectAsState()
    val s = state
    Column(Modifier.fillMaxSize().background(TvMateColors.Chassis).padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            RoundIcon(Ic.Down, { vm.nowPlayingOpen.value = false }, description = "Close")
            Led("Playing on ${s?.tvName ?: "TV"}", TvMateColors.Locked)
        }
        if (s?.title == null) {
            HelpCard("Nothing is playing on the TV. Pick a channel or station to start.")
            return@Column
        }
        val isRadio = s.kind == "radio"
        val ref = MediaRef(if (isRadio) MediaRef.Kind.RADIO else MediaRef.Kind.TV, s.itemId.orEmpty(), s.title.orEmpty(), s.meta, s.logoUrl)
        Column(
            Modifier.fillMaxWidth().background(TvMateColors.Ink, RoundedCornerShape(22.dp)).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ChannelLogo(s.title.orEmpty(), s.logoUrl, size = 54.dp)
                Text(if (isRadio) "RADIO" else "LIVE TV", style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp), color = TvMateColors.Orange)
            }
            Text(s.title.orEmpty().uppercase(), style = MaterialTheme.typography.headlineLarge.copy(fontSize = 38.sp, lineHeight = 36.sp), color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when (s.status) { TvStatus.BUFFERING -> "BUFFERING"; TvStatus.PAUSED -> "PAUSED"; TvStatus.PLAYING -> "● LIVE"; TvStatus.RETRYING -> "RETRYING"; TvStatus.FAILED -> "STOPPED"; TvStatus.IDLE -> "IDLE" },
                    style = MaterialTheme.typography.labelMedium, color = Color.White,
                    modifier = Modifier.background(if (s.status == TvStatus.FAILED) TvMateColors.Fault else TvMateColors.Orange, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
                )
                if (!s.meta.isNullOrBlank()) Text(s.meta.orEmpty(), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
            }
            if (isRadio && s.status == TvStatus.PLAYING) Equalizer()
        }
        if (s.status == TvStatus.RETRYING || s.status == TvStatus.FAILED) {
            Alert(
                if (s.status == TvStatus.FAILED) "This channel isn’t playing" else "This stream stopped",
                s.message ?: "Trying another stream…", color = TvMateColors.Amber,
            )
            if (!isRadio) BigButton("Hide this channel", { vm.hideChannel(ref.id, ref.name); vm.stopTv() }, icon = Ic.EyeOff, style = ButtonStyle.Outline)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!isRadio && s.streamCount > 1) {
                Chip("Stream ${s.streamIndex + 1} of ${s.streamCount}", icon = Ic.Layers, selected = true) {
                    vm.selectStream(ref.id, (s.streamIndex + 1) % s.streamCount)
                }
            }
            Chip(if (ref.key in favorites) "Favorite" else "Add favorite", icon = Ic.Star, selected = ref.key in favorites) { vm.toggleFavorite(ref) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(Ic.SkipBack, { vm.step(-1) }, size = 54.dp, enabled = vm.canStep(-1), description = "Previous")
            RoundIcon(if (s.status == TvStatus.PAUSED) Ic.Play else Ic.Pause, { vm.togglePause() }, size = 76.dp, container = TvMateColors.Orange, tint = Color.White, description = "Play or pause")
            RoundIcon(Ic.SkipForward, { vm.step(1) }, size = 54.dp, enabled = vm.canStep(1), description = "Next")
        }
        VolumeBar(s.volumePercent, s.muted, vm)
        Spacer(Modifier.weight(1f))
        BigButton("Stop on TV", { vm.stopTv() }, icon = Ic.Close, style = ButtonStyle.Outline)
    }
}

@Composable
private fun VolumeBar(percent: Int, muted: Boolean, vm: PhoneViewModel) {
    var value by remember(percent) { mutableFloatStateOf(percent / 100f) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionLabel("TV volume")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RoundIcon(if (muted) Ic.VolumeOff else Ic.VolumeUp, { vm.mute() }, size = 38.dp, description = "Mute")
            androidx.compose.material3.Slider(
                value = value, onValueChange = { value = it }, onValueChangeFinished = { vm.volumeSet((value * 100).toInt()) },
                modifier = Modifier.weight(1f),
                colors = androidx.compose.material3.SliderDefaults.colors(
                    thumbColor = Color.White, activeTrackColor = TvMateColors.Orange, inactiveTrackColor = TvMateColors.Face,
                ),
            )
            Text("${(value * 100).toInt()}", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.width(34.dp), textAlign = TextAlign.End)
        }
    }
}

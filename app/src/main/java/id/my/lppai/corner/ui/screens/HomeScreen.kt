package id.my.lppai.corner.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.lppai.corner.R
import id.my.lppai.corner.data.UnisdaNewsItem
import id.my.lppai.corner.data.UnisdaNewsRepository
import id.my.lppai.corner.data.UnisdaNewsState
import id.my.lppai.corner.jamaah.JamaahReminder
import id.my.lppai.corner.prayer.DailyPrayerSchedule
import id.my.lppai.corner.prayer.PrayerNotifier
import id.my.lppai.corner.prayer.DetectedLocation
import id.my.lppai.corner.prayer.PrayerTimeCalculator
import id.my.lppai.corner.theme.EmeraldDark
import id.my.lppai.corner.theme.EmeraldMedium
import id.my.lppai.corner.theme.EmeraldPrimary
import id.my.lppai.corner.theme.EmeraldSoft
import kotlinx.coroutines.delay
import java.util.Locale

enum class AppTab {
    HOME, QURAN, USTADZ, TAKMIR, LAINNYA, PORTAL
}

@Composable
fun HomeScreen(
    detectedLocation: DetectedLocation,
    isLocating: Boolean,
    onRefreshLocation: () -> Unit,
    onNavigateTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
    hideHeaderLogo: Boolean = false,
    onHeaderLogoBounds: (Rect) -> Unit = {},
) {
    val context = LocalContext.current
    var schedule by remember(detectedLocation) {
        mutableStateOf(
            PrayerTimeCalculator.calculateForNow(
                detectedLocation.latitude,
                detectedLocation.longitude
            )
        )
    }
    var dates by remember { mutableStateOf(PrayerTimeCalculator.getGregorianAndHijriDate()) }
    val (gregorianDate, hijriDate) = dates
    var newsRefreshTick by remember { mutableIntStateOf(0) }
    var newsState by remember { mutableStateOf<UnisdaNewsState>(UnisdaNewsState.Loading) }

    LaunchedEffect(newsRefreshTick) {
        if (newsRefreshTick == 0) {
            val cached = UnisdaNewsRepository.loadCachedNews(context)
            if (cached != null) {
                newsState = UnisdaNewsState.Success(cached.first)
                if (!cached.second) {
                    UnisdaNewsRepository.fetchNews(context).onSuccess {
                        newsState = UnisdaNewsState.Success(it)
                    }
                }
                return@LaunchedEffect
            }
        }
        newsState = UnisdaNewsState.Loading
        if (newsRefreshTick > 0) delay(750L)
        newsState = UnisdaNewsRepository.fetchNews(context).fold(
            onSuccess = { UnisdaNewsState.Success(it) },
            onFailure = { err ->
                val fallback = UnisdaNewsRepository.loadCachedNews(context)?.first
                if (fallback != null) UnisdaNewsState.Success(fallback)
                else UnisdaNewsState.Error(err.message ?: "Gagal memuat berita")
            }
        )
    }

    LaunchedEffect(detectedLocation) {
        // Notifikasi waktu shalat memakai lokasi terbaru; lokasi bawaan tidak boleh menimpa lokasi GPS tersimpan
        if (detectedLocation.isGpsDetected) {
            PrayerNotifier.updateLocation(context, detectedLocation.latitude, detectedLocation.longitude, detectedLocation.cityName)
        }
        while (true) {
            dates = PrayerTimeCalculator.getGregorianAndHijriDate()
            schedule = PrayerTimeCalculator.calculateForNow(
                detectedLocation.latitude,
                detectedLocation.longitude
            )
            delay(1000L)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            HeaderSection(
                gregorianDate = gregorianDate,
                hijriDate = hijriDate,
                detectedLocation = detectedLocation,
                isLocating = isLocating,
                onRefreshLocation = onRefreshLocation,
                hideHeaderLogo = hideHeaderLogo,
                onHeaderLogoBounds = onHeaderLogoBounds,
            )
        }

        item {
            PrayerHeroCard(schedule = schedule)
        }

        item {
            NewsSectionHeader(
                isLoading = newsState is UnisdaNewsState.Loading,
                onRefresh = { newsRefreshTick++ },
                onOpenWebsite = { openExternalUrl(context, "https://unisda.ac.id/") }
            )
        }

        when (val state = newsState) {
            is UnisdaNewsState.Loading -> {
                items(3) {
                    NewsShimmerCard()
                }
            }
            is UnisdaNewsState.Error -> {
                item {
                    NewsStatusCard(
                        isLoading = false,
                        message = state.message,
                        onRetry = { newsRefreshTick++ }
                    )
                }
            }
            is UnisdaNewsState.Success -> {
                if (state.items.isEmpty()) {
                    item {
                        NewsStatusCard(
                            isLoading = false,
                            message = "Belum ada berita terbaru.",
                            onRetry = { newsRefreshTick++ }
                        )
                    }
                } else {
                    items(state.items, key = { it.id }) { article ->
                        val itemAlpha = remember(article.id) { Animatable(0f) }
                        val itemOffset = remember(article.id) { Animatable(24f) }
                        LaunchedEffect(article.id) {
                            itemAlpha.animateTo(1f, tween(320))
                        }
                        LaunchedEffect(article.id) {
                            itemOffset.animateTo(0f, tween(360, easing = FastOutSlowInEasing))
                        }
                        Box(
                            modifier = Modifier.graphicsLayer {
                                alpha = itemAlpha.value
                                translationY = itemOffset.value
                            }
                        ) {
                            NewsCard(
                                item = article,
                                onClick = { openExternalUrl(context, article.url) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderSection(
    gregorianDate: String,
    hijriDate: String,
    detectedLocation: DetectedLocation,
    isLocating: Boolean,
    onRefreshLocation: () -> Unit,
    hideHeaderLogo: Boolean = false,
    onHeaderLogoBounds: (Rect) -> Unit = {},
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo_unisda),
                    contentDescription = "Logo LPPAI Corner",
                    modifier = Modifier
                        .size(42.dp)
                        .onGloballyPositioned { onHeaderLogoBounds(it.boundsInRoot()) }
                        .alpha(if (hideHeaderLogo) 0f else 1f)
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "LPPAI Corner",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                    Text(
                        text = "UNISDA Lamongan",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = EmeraldSoft
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = hijriDate,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = gregorianDate.substringAfter(", "),
                        fontSize = 10.sp,
                        color = EmeraldDark.copy(alpha = 0.75f),
                        maxLines = 1
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(50),
            color = EmeraldSoft,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onRefreshLocation)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Lokasi",
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isLocating) "Mendeteksi lokasi GPS..." else detectedLocation.cityName,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldDark,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onRefreshLocation,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Perbarui Lokasi",
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PrayerHeroCard(schedule: DailyPrayerSchedule) {
    val mainPrayers = schedule.entries.filter { it.isMainPrayer }
    val imsak = schedule.entries.firstOrNull { it.name == "Imsak" }?.formattedTime ?: "--:--"
    val terbit = schedule.entries.firstOrNull { it.name == "Terbit" }?.formattedTime ?: "--:--"

    val cardShape = RoundedCornerShape(20.dp)
    val gold = Color(0xFFF2CF63)
    val mutedText = Color.White.copy(alpha = 0.62f)
    val lineColor = Color.White.copy(alpha = 0.18f)
    // Angka selebar sama agar teks tidak bergeser saat waktu berubah
    val baseStyle = TextStyle(letterSpacing = 0.sp, fontFeatureSettings = "tnum")

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = cardShape,
                ambientColor = EmeraldDark,
                spotColor = EmeraldDark
            )
            .clip(cardShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0F7B4D), Color(0xFF0B5A3A), Color(0xFF08432B))
                )
            )
    ) {
        val compact = maxWidth < 320.dp
        val titleSize = if (compact) 23.sp else 27.sp

        Column(
            modifier = Modifier.padding(
                horizontal = if (compact) 18.dp else 22.dp,
                vertical = 20.dp
            )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val pulseTransition = rememberInfiniteTransition(label = "prayerPulse")
                val haloScale by pulseTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = 2.8f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1400, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "haloScale"
                )
                val haloAlpha by pulseTransition.animateFloat(
                    initialValue = 0.85f,
                    targetValue = 0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1400, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "haloAlpha"
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier.size(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .graphicsLayer {
                                    scaleX = haloScale
                                    scaleY = haloScale
                                    alpha = haloAlpha
                                }
                                .background(gold, CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(gold, CircleShape)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "MENUJU WAKTU SHALAT",
                        style = baseStyle,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = mutedText,
                        letterSpacing = 1.2.sp,
                        maxLines = 1,
                    )
                }
                PrayerInfoText(
                    label = "Kiblat",
                    value = String.format(Locale.US, "%.0f°", schedule.qiblaDegrees),
                    style = baseStyle,
                    labelColor = mutedText
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(modifier = Modifier.weight(1f)) {
                    Text(
                        text = schedule.nextPrayer.name,
                        modifier = Modifier.alignByBaseline(),
                        style = baseStyle,
                        fontSize = titleSize,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.width(if (compact) 6.dp else 9.dp))
                    Text(
                        text = schedule.nextPrayer.formattedTime,
                        modifier = Modifier.alignByBaseline(),
                        style = baseStyle,
                        fontSize = titleSize,
                        fontWeight = FontWeight.Light,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    AnimatedContent(
                        targetState = schedule.countdownText,
                        transitionSpec = {
                            (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 2 }) togetherWith
                                (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 2 })
                        },
                        label = "countdownFlip"
                    ) { text ->
                        Text(
                            text = text,
                            style = baseStyle,
                            fontSize = if (compact) 17.sp else 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = gold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Text(
                        text = "menuju adzan",
                        style = baseStyle,
                        fontSize = 10.sp,
                        color = mutedText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(thickness = 1.dp, color = lineColor)
            Row(modifier = Modifier.fillMaxWidth()) {
                mainPrayers.forEach { prayer ->
                    val isNext = prayer.name == schedule.nextPrayer.name
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (isNext) Color.White.copy(alpha = 0.10f)
                                else Color.Transparent
                            )
                            .padding(bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.56f)
                                .height(2.dp)
                                .clip(RoundedCornerShape(bottomStart = 2.dp, bottomEnd = 2.dp))
                                .background(if (isNext) gold else Color.Transparent)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = prayer.name,
                            style = baseStyle,
                            fontSize = 11.sp,
                            fontWeight = if (isNext) FontWeight.Medium else FontWeight.Normal,
                            color = if (isNext) gold else mutedText,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = prayer.formattedTime,
                            style = baseStyle,
                            fontSize = 15.sp,
                            fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                        PrayerNotifyToggle(prayer = prayer.name)
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = lineColor)
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PrayerInfoText(label = "Imsak", value = imsak, style = baseStyle, labelColor = mutedText)
                Box(
                    modifier = Modifier
                        .padding(horizontal = 9.dp)
                        .size(3.dp)
                        .background(Color.White.copy(alpha = 0.3f), CircleShape)
                )
                PrayerInfoText(label = "Terbit", value = terbit, style = baseStyle, labelColor = mutedText)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Jamaah Dzuhur di UNISDA memakai jam tetap, bukan waktu adzan
                PrayerInfoText(
                    label = "Jamaah Dzuhur",
                    value = JamaahReminder.JAMAAH_TIME_LABEL,
                    style = baseStyle,
                    labelColor = gold
                )
                Spacer(modifier = Modifier.weight(1f))
                JamaahCallToggle()
            }
        }
    }
}

@Composable
private fun PrayerInfoText(label: String, value: String, style: TextStyle, labelColor: Color) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = labelColor)) { append("$label ") }
            withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) { append(value) }
        },
        style = style,
        fontSize = 11.sp,
        maxLines = 1,
        softWrap = false
    )
}

@Composable
private fun NewsSectionHeader(
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onOpenWebsite: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Berita UNISDA",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Kabar terbaru dari unisda.ac.id",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onRefresh,
                enabled = !isLoading,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Muat ulang berita",
                    tint = EmeraldPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            TextButton(onClick = onOpenWebsite) {
                Text(
                    text = "Web",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EmeraldPrimary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    tint = EmeraldPrimary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun NewsStatusCard(
    isLoading: Boolean,
    message: String,
    onRetry: (() -> Unit)? = null,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp,
                    color = EmeraldPrimary
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Article,
                    contentDescription = null,
                    tint = EmeraldPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = message,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (!isLoading && onRetry != null) {
                TextButton(onClick = onRetry) {
                    Text(
                        text = "Coba Lagi",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun NewsShimmerCard() {
    val transition = rememberInfiniteTransition(label = "newsShimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerShift"
    )
    val base = MaterialTheme.colorScheme.surfaceVariant
    val shimmerBrush = Brush.linearGradient(
        colors = listOf(base.copy(alpha = 0.45f), base.copy(alpha = 0.85f), base.copy(alpha = 0.45f)),
        start = Offset(shift, 0f),
        end = Offset(shift + 260f, 120f)
    )
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(shimmerBrush)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(shimmerBrush)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.65f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(shimmerBrush)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.35f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(shimmerBrush)
                )
            }
        }
    }
}

@Composable
private fun NewsCard(
    item: UnisdaNewsItem,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    var thumbnail by remember(item.imageUrl) { mutableStateOf<ImageBitmap?>(null) }
    var loadingThumb by remember(item.imageUrl) { mutableStateOf(item.imageUrl != null) }
    LaunchedEffect(item.imageUrl) {
        val url = item.imageUrl
        if (url == null) {
            loadingThumb = false
            return@LaunchedEffect
        }
        loadingThumb = true
        thumbnail = UnisdaNewsRepository.loadThumbnail(url, context)
        loadingThumb = false
    }

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(120),
        label = "newsCardScale"
    )

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(EmeraldSoft),
                contentAlignment = Alignment.Center
            ) {
                val bitmap = thumbnail
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (loadingThumb) {
                    val thumbTransition = rememberInfiniteTransition(label = "thumbShimmer")
                    val shift by thumbTransition.animateFloat(
                        initialValue = -150f,
                        targetValue = 300f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1000, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "thumbShift"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        EmeraldSoft,
                                        EmeraldPrimary.copy(alpha = 0.22f),
                                        EmeraldSoft
                                    ),
                                    start = Offset(shift, 0f),
                                    end = Offset(shift + 120f, 84f)
                                )
                            )
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Article,
                        contentDescription = null,
                        tint = EmeraldPrimary.copy(alpha = 0.7f),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (item.publishedLabel.isNotBlank()) {
                    Text(
                        text = item.publishedLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldPrimary,
                        maxLines = 1
                    )
                }
                Text(
                    text = item.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 19.sp
                )
                if (item.excerpt.isNotBlank()) {
                    Text(
                        text = item.excerpt,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    }
}

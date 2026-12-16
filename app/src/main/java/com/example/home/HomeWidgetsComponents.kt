package com.example.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.offset
import coil.compose.AsyncImage
import com.example.R
import com.example.atelier.AestheticFrameStyle
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitFilterChip
import com.example.atelier.OrbitHeroWordmark
import com.example.atelier.OrbitPanel
import com.example.atelier.aestheticBorderStroke
import com.example.atelier.cardShape
import com.example.atelier.chipShape
import com.example.atelier.drawAestheticFrameSurface
import com.example.atelier.effectiveHardShadowDp
import com.example.atelier.extraBottomPaddingDp
import com.example.atelier.extraTopPaddingDp
import com.example.atelier.parseHexColor
import com.example.core.firebase.IntelligenceConversation
import com.example.core.firebase.OrbitCollectionItem
import com.example.core.firebase.OrbitUserProfile
import com.example.core.firebase.SingulusIdentity
import com.example.core.network.SpotifyPlaybackState
import com.example.customization.HomeDesktopConfig
import com.example.customization.LocalOrbitProfile
import com.example.customization.LogoPosition
import com.example.customization.MusicPlayerPillarSettings
import com.example.customization.OrbitPresetProfiles
import com.example.customization.OrbitThemeProfile
import com.example.customization.PillarCardConfig
import com.example.customization.SearchBarConfig
import com.example.customization.SearchBarStyle
import com.example.customization.VisualMaterialType
import com.example.customization.resolveOrbitIcon
import com.example.singulus.decodePortraitBase64
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OrbitDesktopHeroWidget(
    profile: OrbitThemeProfile,
    userProfile: OrbitUserProfile?,
    isSignedIn: Boolean,
    searchQuery: String,
    editMode: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onToggleEditMode: () -> Unit,
    onOpenCustomization: () -> Unit,
    onOpenAccount: () -> Unit,
    heightDp: Int = 250
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val g = profile.global
    val home = profile.home
    val effectiveFrame = if (g.frameStyle != AestheticFrameStyle.CLEAN) g.frameStyle else aes.frameStyle
    val heroRes = com.example.atelier.resolveAestheticDrawableRes(g.wallpaperImageResKey)
        .let { if (it != 0) it else R.drawable.img_atelier_frutiger_metro }
    val heroShape = when (effectiveFrame) {
        AestheticFrameStyle.BRUTALIST_INK_BLOCK,
        AestheticFrameStyle.RETRO_OS_BEVEL,
        AestheticFrameStyle.LOMO_FILM_STRIP -> RoundedCornerShape(0.dp)
        else -> aes.cardShape()
    }
    val pillShape = when (effectiveFrame) {
        AestheticFrameStyle.BRUTALIST_INK_BLOCK,
        AestheticFrameStyle.RETRO_OS_BEVEL,
        AestheticFrameStyle.LOMO_FILM_STRIP -> RoundedCornerShape(0.dp)
        else -> RoundedCornerShape(50)
    }
    val heroHardShadow = effectiveFrame.effectiveHardShadowDp(aes.shapes.hardShadowOffsetDp)

    Box(modifier = Modifier.fillMaxWidth()) {
        if (heroHardShadow > 0) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = heroHardShadow.dp, y = heroHardShadow.dp)
                    .background(c.border, heroShape)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heightDp.coerceAtLeast(190).dp)
                .clip(heroShape)
                .aestheticBorderStroke(effectiveFrame, c, g, c.primary, heroShape)
        ) {
            if (g.wallpaperOpacity > 0.05f) {
                if (g.wallpaperCustomUri.isNotBlank()) {
                    AsyncImage(
                        model = g.wallpaperCustomUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().alpha(0.76f)
                    )
                } else if (g.wallpaperImageResKey.isNotBlank()) {
                    Image(
                        painter = painterResource(heroRes),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().alpha(0.78f)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to c.background.copy(alpha = 0.08f),
                            0.55f to c.background.copy(alpha = 0.36f),
                            1.0f to c.background.copy(alpha = 0.80f)
                        )
                    )
                    .drawBehind {
                        val w = size.width
                        val h = size.height
                        when (effectiveFrame) {
                            AestheticFrameStyle.RETRO_OS_BEVEL -> {
                                val barH = 24.dp.toPx()
                                drawRect(
                                    brush = Brush.horizontalGradient(listOf(c.primary, c.secondary)),
                                    topLeft = Offset(0f, 0f),
                                    size = androidx.compose.ui.geometry.Size(w, barH)
                                )
                                drawLine(c.border, Offset(0f, barH), Offset(w, barH), 1.5.dp.toPx())
                            }
                            AestheticFrameStyle.LOMO_FILM_STRIP -> {
                                val barH = 12.dp.toPx()
                                drawRect(Color(0xFF0A0908).copy(alpha = 0.90f), Offset(0f, 0f), androidx.compose.ui.geometry.Size(w, barH))
                                drawRect(Color(0xFF0A0908).copy(alpha = 0.90f), Offset(0f, h - barH), androidx.compose.ui.geometry.Size(w, barH))
                                var fx = 8.dp.toPx()
                                while (fx < w - 10.dp.toPx()) {
                                    drawRect(Color(0xFFF3E7D4).copy(alpha = 0.8f), Offset(fx, 3.dp.toPx()), androidx.compose.ui.geometry.Size(7.dp.toPx(), 6.dp.toPx()))
                                    drawRect(Color(0xFFF3E7D4).copy(alpha = 0.8f), Offset(fx, h - barH + 3.dp.toPx()), androidx.compose.ui.geometry.Size(7.dp.toPx(), 6.dp.toPx()))
                                    fx += 18.dp.toPx()
                                }
                            }
                            AestheticFrameStyle.KITSCH_DINER_CHROME -> {
                                val cellW = 11.dp.toPx()
                                val barH = 6.dp.toPx()
                                var cx = 0f
                                var col = 0
                                while (cx < w) {
                                    drawRect(if (col % 2 == 0) c.border else Color.White, Offset(cx, h - barH), androidx.compose.ui.geometry.Size(cellW, barH))
                                    cx += cellW
                                    col++
                                }
                            }
                            AestheticFrameStyle.AERO_AQUA_GLASS -> {
                                drawRect(
                                    brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.36f), Color.Transparent)),
                                    size = androidx.compose.ui.geometry.Size(w, h * 0.35f)
                                )
                            }
                            else -> Unit
                        }
                    }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .padding(
                        top = if (effectiveFrame == AestheticFrameStyle.RETRO_OS_BEVEL) 20.dp else effectiveFrame.extraTopPaddingDp(true),
                        bottom = effectiveFrame.extraBottomPaddingDp(true)
                    ),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top controls row: Quick Edit / Customize + Account pill
                val pillBg = if (g.isDark) c.surfaceOpaque.copy(alpha = 0.72f) else c.surfaceOpaque.copy(alpha = 0.90f)
                val pillBorder = if (g.isDark) Color.White.copy(alpha = 0.35f) else c.border.copy(alpha = 0.65f)
                val pillContent = if (g.isDark) Color.White else c.textPrimary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = pillShape,
                            color = if (editMode) c.primary else pillBg,
                            border = BorderStroke(1.dp, if (editMode) c.primary else pillBorder),
                            modifier = Modifier
                                .clickable(role = Role.Button, onClick = onToggleEditMode)
                                .testTag("home_edit_desktop_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Editar escritorio", tint = if (editMode) c.onPrimary else pillContent, modifier = Modifier.size(14.dp))
                                Text(if (editMode) "Listo" else "Editar", style = MaterialTheme.typography.labelSmall, color = if (editMode) c.onPrimary else pillContent)
                            }
                        }
                        Surface(
                            shape = pillShape,
                            color = pillBg,
                            border = BorderStroke(1.dp, pillBorder),
                            modifier = Modifier
                                .clickable(role = Role.Button, onClick = onOpenCustomization)
                                .testTag("home_open_customization_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = "Personalización", tint = pillContent, modifier = Modifier.size(14.dp))
                                Text("Personalizar", style = MaterialTheme.typography.labelSmall, color = pillContent)
                            }
                        }
                    }

                    Surface(
                        shape = pillShape,
                        color = pillBg,
                        border = BorderStroke(1.dp, pillBorder),
                        modifier = Modifier
                            .clickable(role = Role.Button, onClick = onOpenAccount)
                            .testTag("home_account_status_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.AccountCircle,
                                contentDescription = "Cuenta",
                                tint = if (isSignedIn) c.primary else pillContent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isSignedIn) {
                                    "${userProfile?.orbitHandle ?: "@orbit"} · ${userProfile?.searchTokensRemaining ?: 60} tok"
                                } else {
                                    "Sin cuenta"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = pillContent
                            )
                        }
                    }
                }

                // Configurable Logo & Tagline Position
                if (home.logoPosition != LogoPosition.HIDDEN) {
                    val hAlign = when (home.logoPosition) {
                        LogoPosition.LEFT -> Alignment.Start
                        LogoPosition.RIGHT -> Alignment.End
                        else -> Alignment.CenterHorizontally
                    }
                    val textAlign = when (home.logoPosition) {
                        LogoPosition.LEFT -> TextAlign.Start
                        LogoPosition.RIGHT -> TextAlign.End
                        else -> TextAlign.Center
                    }
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = hAlign) {
                        if (home.logoText.equals("ORBIT", ignoreCase = true)) {
                            OrbitHeroWordmark(tint = if (g.isDark) Color.White else c.textPrimary)
                        } else {
                            Text(
                                text = home.logoText,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (g.isDark) Color.White else c.textPrimary
                            )
                        }
                        if (home.showTagline && home.taglineText.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = home.taglineText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (g.isDark) Color.White.copy(alpha = 0.92f) else c.textSecondary,
                                textAlign = textAlign,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                OrbitConfigurableSearchBar(
                    config = profile.search,
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    onSubmit = { onSubmitSearch(searchQuery) }
                )
            }
        }
    }
}

@Composable
fun OrbitConfigurableSearchBar(
    config: SearchBarConfig,
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (config.style == SearchBarStyle.HIDDEN) return
    val profile = LocalOrbitProfile.current
    val aes = LocalOrbitAesthetic.current
    val g = profile.global
    val c = aes.colors
    val effectiveFrame = if (g.frameStyle != AestheticFrameStyle.CLEAN) g.frameStyle else aes.frameStyle
    val shape = when (effectiveFrame) {
        AestheticFrameStyle.BRUTALIST_INK_BLOCK,
        AestheticFrameStyle.RETRO_OS_BEVEL,
        AestheticFrameStyle.LOMO_FILM_STRIP -> RoundedCornerShape(0.dp)
        else -> if (aes.shapes.cutCorners) CutCornerShape(config.cornerDp.coerceAtMost(20).dp) else RoundedCornerShape(config.cornerDp.dp)
    }

    val bg = when (config.style) {
        SearchBarStyle.FROSTED_PILL -> if (g.isDark) c.surfaceOpaque.copy(alpha = 0.78f) else c.surfaceOpaque.copy(alpha = 0.94f)
        SearchBarStyle.OUTLINED_BOX -> c.surfaceOpaque.copy(alpha = 0.65f)
        SearchBarStyle.MINIMAL_LINE -> Color.Transparent
        SearchBarStyle.SOLID_CARD -> c.surfaceElevated
        SearchBarStyle.HIDDEN -> Color.Transparent
    }
    val border = when {
        config.style == SearchBarStyle.MINIMAL_LINE -> null
        effectiveFrame == AestheticFrameStyle.BRUTALIST_INK_BLOCK -> BorderStroke(2.2.dp, c.border)
        effectiveFrame == AestheticFrameStyle.RETRO_OS_BEVEL -> BorderStroke(1.8.dp, Color.White.copy(alpha = 0.75f))
        effectiveFrame == AestheticFrameStyle.GLITTER_Y2K_BLING -> BorderStroke(1.6.dp, Brush.horizontalGradient(listOf(c.primary, c.secondary, c.tertiary)))
        effectiveFrame == AestheticFrameStyle.AERO_AQUA_GLASS -> BorderStroke(1.3.dp, Color.White.copy(alpha = 0.85f))
        config.style == SearchBarStyle.OUTLINED_BOX -> BorderStroke(g.borderWidthDp.coerceAtLeast(1.4f).dp, c.primary)
        else -> BorderStroke(g.borderWidthDp.coerceAtLeast(0.8f).dp, c.border.copy(alpha = g.borderAlpha))
    }
    val contentColor = if (g.isDark && config.style == SearchBarStyle.FROSTED_PILL) Color.White else c.textPrimary
    val shadowOff = effectiveFrame.effectiveHardShadowDp(aes.shapes.hardShadowOffsetDp)

    Box(modifier = modifier.fillMaxWidth().height(config.heightDp.dp)) {
        if (shadowOff > 0 && config.style != SearchBarStyle.MINIMAL_LINE) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = shadowOff.dp, y = shadowOff.dp)
                    .background(c.border, shape)
            )
        }
        Surface(
            shape = shape,
            color = bg,
            border = border,
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Buscar",
                    tint = contentColor.copy(alpha = 0.9f),
                    modifier = Modifier.size(20.dp).clickable(onClick = onSubmit)
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = config.placeholderText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = contentColor.copy(alpha = 0.68f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = contentColor),
                        cursorBrush = SolidColor(c.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                        modifier = Modifier.fillMaxWidth().testTag("home_search_input")
                    )
                }
            }
            if (config.style == SearchBarStyle.MINIMAL_LINE) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(c.primary.copy(alpha = 0.7f))
                )
            }
        }
        }
    }
}

@Composable
fun OrbitConfigurablePillarGrid(
    home: HomeDesktopConfig,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = LocalOrbitProfile.current
    val visibleCards = home.pillarCards.filter { it.visible }
    if (visibleCards.isEmpty()) return

    val cornerDp = profile.global.cardCornerDp.coerceAtMost(24)

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val cols = when {
            maxWidth < 460.dp -> home.pillarColumns.coerceAtMost(2)
            else -> home.pillarColumns.coerceIn(1, 4)
        }
        Column(verticalArrangement = Arrangement.spacedBy(profile.global.itemGapDp.dp)) {
            visibleCards.chunked(cols).forEach { rowCards ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(profile.global.itemGapDp.dp)
                ) {
                    rowCards.forEach { card ->
                        ConfigurablePillarTile(
                            card = card,
                            cornerDp = cornerDp,
                            onClick = { onNavigate(card.route) },
                            modifier = Modifier.weight(1f).height(if (cols <= 2) 114.dp else 126.dp)
                        )
                    }
                    repeat(cols - rowCards.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfigurablePillarTile(
    card: PillarCardConfig,
    cornerDp: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = LocalOrbitProfile.current
    val aes = LocalOrbitAesthetic.current
    val g = profile.global
    val c = aes.colors
    val effectiveFrame = if (g.frameStyle != AestheticFrameStyle.CLEAN) g.frameStyle else aes.frameStyle
    val shape = when (effectiveFrame) {
        AestheticFrameStyle.BRUTALIST_INK_BLOCK,
        AestheticFrameStyle.RETRO_OS_BEVEL,
        AestheticFrameStyle.LOMO_FILM_STRIP -> RoundedCornerShape(0.dp)
        else -> if (aes.shapes.cutCorners) CutCornerShape(cornerDp.dp) else RoundedCornerShape(cornerDp.dp)
    }
    val start = parseHexColor(card.bgStartHex, Color(0xFF6B7CFF))
    val end = parseHexColor(card.bgEndHex, Color(0xFF3E4BC8))
    val shadowOff = effectiveFrame.effectiveHardShadowDp(aes.shapes.hardShadowOffsetDp)
    val isGloss = effectiveFrame == AestheticFrameStyle.AERO_AQUA_GLASS ||
        effectiveFrame == AestheticFrameStyle.KITSCH_DINER_CHROME ||
        effectiveFrame == AestheticFrameStyle.GLITTER_Y2K_BLING ||
        g.materialType == VisualMaterialType.ACRYLIC_GLOSS ||
        g.materialType == VisualMaterialType.CHROME_METAL

    Box(modifier = modifier) {
        if (shadowOff > 0) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = shadowOff.dp, y = shadowOff.dp)
                    .background(c.border, shape)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    drawRect(
                        Brush.linearGradient(
                            colors = when {
                                effectiveFrame == AestheticFrameStyle.BRUTALIST_INK_BLOCK -> listOf(start, start)
                                effectiveFrame == AestheticFrameStyle.KITSCH_DINER_CHROME || g.materialType == VisualMaterialType.CHROME_METAL -> listOf(start, end, start.copy(alpha = 0.94f))
                                else -> listOf(start.copy(alpha = 0.92f), end.copy(alpha = 0.90f))
                            },
                            start = Offset(0f, 0f),
                            end = Offset(w, h)
                        )
                    )
                    if (isGloss && g.specularStrength > 0.05f) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.White.copy(alpha = 0.42f * g.specularStrength),
                                0.52f to Color.Transparent
                            ),
                            size = androidx.compose.ui.geometry.Size(w, h * 0.52f)
                        )
                    }
                    when (effectiveFrame) {
                        AestheticFrameStyle.RETRO_OS_BEVEL -> {
                            drawRect(Color.Black.copy(alpha = 0.25f), Offset(0f, 0f), androidx.compose.ui.geometry.Size(w, 10.dp.toPx()))
                            drawLine(Color.White.copy(alpha = 0.75f), Offset(0f, 0f), Offset(w, 0f), 1.5.dp.toPx())
                            drawLine(Color.White.copy(alpha = 0.75f), Offset(0f, 0f), Offset(0f, h), 1.5.dp.toPx())
                        }
                        AestheticFrameStyle.KITSCH_DINER_CHROME -> {
                            val cellW = 8.dp.toPx()
                            var cx = 0f
                            var odd = false
                            while (cx < w) {
                                drawRect(if (odd) c.border else Color.White, Offset(cx, h - 5.dp.toPx()), androidx.compose.ui.geometry.Size(cellW, 5.dp.toPx()))
                                cx += cellW
                                odd = !odd
                            }
                        }
                        AestheticFrameStyle.LOMO_FILM_STRIP -> {
                            drawRect(Color(0xFF0A0908).copy(alpha = 0.85f), Offset(0f, 0f), androidx.compose.ui.geometry.Size(w, 7.dp.toPx()))
                            var fx = 6.dp.toPx()
                            while (fx < w - 6.dp.toPx()) {
                                drawRect(Color(0xFFF3E7D4).copy(alpha = 0.8f), Offset(fx, 1.5.dp.toPx()), androidx.compose.ui.geometry.Size(5.dp.toPx(), 4.dp.toPx()))
                                fx += 12.dp.toPx()
                            }
                        }
                        AestheticFrameStyle.GLITTER_Y2K_BLING -> {
                            drawCircle(Color.White.copy(alpha = 0.85f), 2.5.dp.toPx(), Offset(w - 14.dp.toPx(), 14.dp.toPx()))
                            drawCircle(Color.White.copy(alpha = 0.65f), 1.6.dp.toPx(), Offset(w - 24.dp.toPx(), 20.dp.toPx()))
                        }
                        else -> Unit
                    }
                }
                .border(
                    width = when (effectiveFrame) {
                        AestheticFrameStyle.BRUTALIST_INK_BLOCK -> 2.2.dp
                        AestheticFrameStyle.GLITTER_Y2K_BLING -> 1.8.dp
                        else -> g.borderWidthDp.coerceAtLeast(if (shadowOff > 0) 1.8f else 1.0f).dp
                    },
                    color = when (effectiveFrame) {
                        AestheticFrameStyle.BRUTALIST_INK_BLOCK -> c.border
                        AestheticFrameStyle.GLITTER_Y2K_BLING -> Color.White.copy(alpha = 0.85f)
                        else -> if (shadowOff > 0) c.border else Color.White.copy(alpha = g.borderAlpha.coerceAtLeast(0.32f))
                    },
                    shape = shape
                )
                .clickable(role = Role.Button, onClick = onClick)
                .testTag("home_card_${card.route}")
                .padding(13.dp)
                .padding(top = if (effectiveFrame == AestheticFrameStyle.RETRO_OS_BEVEL || effectiveFrame == AestheticFrameStyle.LOMO_FILM_STRIP) 4.dp else 0.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                if (card.showIcon) {
                    Icon(
                        imageVector = resolveOrbitIcon(card.iconKey, g.iconStyle),
                        contentDescription = card.title,
                        tint = Color.White,
                        modifier = Modifier.size(g.iconSizeDp.dp)
                    )
                }
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (g.uppercaseHeaders || effectiveFrame == AestheticFrameStyle.BRUTALIST_INK_BLOCK) card.title.uppercase() else card.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
                    }
                    if (card.showSubtitle && card.subtitle.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = card.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ConfigurablePlayerWidget(
    settings: MusicPlayerPillarSettings,
    spotifyPlayback: SpotifyPlaybackState?,
    spotifyConnected: Boolean,
    heightDp: Int,
    customBgHex: String,
    onOpenMusic: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val g = LocalOrbitProfile.current.global
    val c = aes.colors
    val effectiveFrame = if (g.frameStyle != AestheticFrameStyle.CLEAN) g.frameStyle else aes.frameStyle
    val track = spotifyPlayback?.track
    val isVinyl = settings.playerLayout == "VINYL_ORBIT" || effectiveFrame == AestheticFrameStyle.KITSCH_DINER_CHROME
    val coverShape = when {
        isVinyl -> CircleShape
        effectiveFrame == AestheticFrameStyle.BRUTALIST_INK_BLOCK ||
            effectiveFrame == AestheticFrameStyle.RETRO_OS_BEVEL ||
            effectiveFrame == AestheticFrameStyle.LOMO_FILM_STRIP -> RoundedCornerShape(0.dp)
        else -> RoundedCornerShape(settings.coverCornerDp)
    }
    val customAccent = if (settings.override.useIndependentTheme) parseHexColor(settings.override.customPrimaryHex, aes.departmentAccents.music) else aes.departmentAccents.music
    val panelAccent = if (customBgHex.isNotBlank()) parseHexColor(customBgHex, customAccent) else customAccent

    OrbitPanel(
        accentColor = panelAccent,
        onClick = onOpenMusic,
        contentPadding = PaddingValues(14.dp),
        frameLabel = "ORBIT_AMP.EXE",
        compactFrame = true,
        modifier = modifier.height((heightDp.coerceAtLeast(164) + if (effectiveFrame == AestheticFrameStyle.RETRO_OS_BEVEL || effectiveFrame == AestheticFrameStyle.LOMO_FILM_STRIP) 20 else 0).dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.MusicNote, contentDescription = null, tint = panelAccent, modifier = Modifier.size(18.dp))
            Text(
                text = when (effectiveFrame) {
                    AestheticFrameStyle.KITSCH_DINER_CHROME -> "Jukebox 45 RPM"
                    AestheticFrameStyle.LOMO_FILM_STRIP -> "Deck 35mm"
                    else -> "Player"
                },
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary
            )
            Spacer(Modifier.weight(1f))
            if (settings.showDeviceBadge && track != null) {
                Text(spotifyPlayback.activeDeviceName, style = MaterialTheme.typography.labelSmall, color = panelAccent, maxLines = 1)
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val coverSize = settings.coverSizeDp.coerceIn(42, 74).dp
            if (track != null && track.imageUrl.isNotBlank()) {
                AsyncImage(
                    model = track.imageUrl,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(coverSize).clip(coverShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(coverSize)
                        .clip(coverShape)
                        .background(c.surfaceElevated.copy(alpha = 0.65f))
                        .border(1.dp, c.border, coverShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = "Reproductor vacío", tint = c.textSecondary, modifier = Modifier.size(24.dp))
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                                track == null -> "Sin reproducción"
                                spotifyPlayback.isPlaying -> "En reproducción"
                                else -> "En pausa"
                            },
                    style = MaterialTheme.typography.labelSmall,
                    color = panelAccent
                )
                Text(
                    text = track?.title ?: "Nada sonando aún",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track?.artist ?: if (spotifyConnected) "Elige una pista en Music" else "Conecta Spotify en Music",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (settings.showVisualizer && spotifyPlayback?.isPlaying == true) {
                MiniVisualizerBars(tint = panelAccent)
            } else {
                Icon(Icons.Default.FavoriteBorder, contentDescription = null, tint = c.textSecondary.copy(alpha = if (track != null) 0.9f else 0.35f), modifier = Modifier.size(20.dp))
            }
        }

        Spacer(Modifier.weight(1f))

        if (settings.showProgressBar && settings.playerLayout != "MINIMAL_BAR") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(c.border.copy(alpha = 0.3f))
            ) {
                if (track != null && track.durationMs > 0) {
                    val frac = (spotifyPlayback.progressMs.toFloat() / track.durationMs.toFloat()).coerceIn(0f, 1f)
                    Box(modifier = Modifier.fillMaxWidth(frac).height(3.dp).background(panelAccent))
                }
            }
            Spacer(Modifier.height(3.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatMs(spotifyPlayback?.progressMs ?: 0L), style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                Text(formatMs(track?.durationMs ?: 0L), style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            if (settings.showShuffleRepeat) {
                Icon(Icons.Default.Shuffle, contentDescription = null, tint = c.textSecondary.copy(alpha = 0.45f), modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { if (track != null) onPrev() else onOpenMusic() }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.SkipPrevious, contentDescription = "Anterior", tint = if (track != null) c.textPrimary else c.textSecondary.copy(alpha = 0.5f))
            }
            val btnShape = when (settings.controlButtonStyle) {
                "OUTLINE_SHARP" -> RoundedCornerShape(6.dp)
                else -> CircleShape
            }
            Surface(
                shape = btnShape,
                color = if (settings.controlButtonStyle == "OUTLINE_SHARP") Color.Transparent else panelAccent.copy(alpha = if (track != null) 0.92f else 0.28f),
                border = if (settings.controlButtonStyle == "OUTLINE_SHARP") BorderStroke(1.5.dp, panelAccent) else null,
                modifier = Modifier.size(38.dp).clickable { if (track != null) onTogglePlayPause() else onOpenMusic() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (spotifyPlayback?.isPlaying == true) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (spotifyPlayback?.isPlaying == true) "Pausar" else "Reproducir",
                        tint = if (settings.controlButtonStyle == "OUTLINE_SHARP") panelAccent else c.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            IconButton(onClick = { if (track != null) onNext() else onOpenMusic() }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.SkipNext, contentDescription = "Siguiente", tint = if (track != null) c.textPrimary else c.textSecondary.copy(alpha = 0.5f))
            }
            if (settings.showShuffleRepeat) {
                Icon(Icons.Default.Repeat, contentDescription = null, tint = c.textSecondary.copy(alpha = 0.45f), modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun MiniVisualizerBars(tint: Color) {
    val inf = rememberInfiniteTransition(label = "viz")
    val p1 by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse), label = "v1")
    val p2 by inf.animateFloat(0.95f, 0.25f, infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse), label = "v2")
    val p3 by inf.animateFloat(0.4f, 0.9f, infiniteRepeatable(tween(480, easing = LinearEasing), RepeatMode.Reverse), label = "v3")
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.height(22.dp)) {
        listOf(p1, p2, p3, p1).forEach { h ->
            Box(Modifier.width(3.dp).height((20f * h).dp).clip(CircleShape).background(tint))
        }
    }
}

@Composable
fun AtelierShowcaseWidget(
    profile: OrbitThemeProfile,
    heightDp: Int,
    onOpenAtelier: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val g = LocalOrbitProfile.current.global
    val c = aes.colors
    val effectiveFrame = if (g.frameStyle != AestheticFrameStyle.CLEAN) g.frameStyle else aes.frameStyle
    val artRes = com.example.atelier.resolveAestheticDrawableRes(profile.global.wallpaperImageResKey)
    val shape = when (effectiveFrame) {
        AestheticFrameStyle.BRUTALIST_INK_BLOCK,
        AestheticFrameStyle.RETRO_OS_BEVEL,
        AestheticFrameStyle.LOMO_FILM_STRIP -> RoundedCornerShape(0.dp)
        else -> aes.cardShape()
    }
    val shadowOff = effectiveFrame.effectiveHardShadowDp(aes.shapes.hardShadowOffsetDp)
    Box(modifier = modifier) {
        if (shadowOff > 0) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = shadowOff.dp, y = shadowOff.dp)
                    .background(c.border, shape)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heightDp.coerceAtLeast(164).dp)
                .clip(shape)
                .aestheticBorderStroke(effectiveFrame, c, g, c.secondary, shape)
                .clickable(role = Role.Button, onClick = onOpenAtelier)
        ) {
            if (profile.global.wallpaperCustomUri.isNotBlank()) {
                AsyncImage(model = profile.global.wallpaperCustomUri, contentDescription = profile.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else if (artRes != 0) {
                Image(painter = painterResource(artRes), contentDescription = profile.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(aes.colors.primary, aes.colors.secondary, aes.colors.backgroundSecondary)
                            )
                        )
                )
            }
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xFF0A1432).copy(alpha = 0.88f),
                        0.68f to Color(0xFF0A1432).copy(alpha = 0.50f),
                        1.0f to Color.Transparent
                    )
                )
            )
            Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Palette, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text("Atelier · ${effectiveFrame.label}", style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column {
                    Text("Perfil visual activo", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.84f))
                    Text(profile.name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(profile.description, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.86f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.20f), border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.44f))) {
                    Text("Explorar estética →", style = MaterialTheme.typography.labelMedium, color = Color.White, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
        }
    }
}

@Composable
fun IntelligenceSummaryWidget(
    latestConv: IntelligenceConversation?,
    userProfile: OrbitUserProfile?,
    isSignedIn: Boolean,
    accentHex: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val accent = if (accentHex.isNotBlank()) parseHexColor(accentHex, c.primary) else c.primary
    OrbitPanel(
        accentColor = accent,
        onClick = onOpen,
        frameLabel = "INTELLIGENCE.EXE",
        compactFrame = true,
        modifier = modifier
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(resolveOrbitIcon("auto_awesome", LocalOrbitProfile.current.global.iconStyle), contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text("Intelligence", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            Spacer(Modifier.weight(1f))
            Text(if (isSignedIn) "${userProfile?.searchTokensRemaining ?: 60} tok" else "Catálogo", style = MaterialTheme.typography.labelSmall, color = accent)
        }
        Spacer(Modifier.height(6.dp))
        Text(latestConv?.title ?: "Model Finder y OpenRouter", style = MaterialTheme.typography.titleMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            latestConv?.lastMessagePreview?.ifBlank { "Usa @busca, @exhaustivo o @investigación." } ?: "Descubre modelos o investiga con Tavily.",
            style = MaterialTheme.typography.bodyMedium,
            color = c.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SingulusSummaryWidget(
    featuredIdentity: SingulusIdentity?,
    isSignedIn: Boolean,
    accentHex: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val accent = if (accentHex.isNotBlank()) parseHexColor(accentHex, aes.departmentAccents.singulus) else aes.departmentAccents.singulus
    OrbitPanel(
        accentColor = accent,
        onClick = onOpen,
        frameLabel = "SINGULUS.DLL",
        compactFrame = true,
        modifier = modifier
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(resolveOrbitIcon("face", LocalOrbitProfile.current.global.iconStyle), contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text("Singulus", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val bmp = remember(featuredIdentity?.portraitBase64) { featuredIdentity?.portraitBase64?.let(::decodePortraitBase64) }
            if (bmp != null) {
                Image(bitmap = bmp.asImageBitmap(), contentDescription = featuredIdentity?.name, contentScale = ContentScale.Crop, modifier = Modifier.size(42.dp).clip(aes.chipShape()))
            } else {
                Box(modifier = Modifier.size(42.dp).clip(aes.chipShape()).background(c.surfaceElevated), contentAlignment = Alignment.Center) {
                    Icon(resolveOrbitIcon("face", LocalOrbitProfile.current.global.iconStyle), contentDescription = null, tint = accent)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(featuredIdentity?.name ?: if (isSignedIn) "Sin identidades aún" else "Identidades IA", style = MaterialTheme.typography.titleMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(featuredIdentity?.archetype ?: "Personalidad y memoria aislada", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun ClockTelemetryWidget(profile: OrbitThemeProfile, modifier: Modifier = Modifier) {
    val c = LocalOrbitAesthetic.current.colors
    val timeText = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }
    val dateText = remember { SimpleDateFormat("EEE, d MMM", Locale("es", "ES")).format(Date()) }
    OrbitPanel(
        accentColor = c.primary,
        contentPadding = PaddingValues(14.dp),
        frameLabel = "RELOJ.SYS",
        compactFrame = true,
        modifier = modifier
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(timeText, style = MaterialTheme.typography.displaySmall, color = c.textPrimary)
                Text(dateText.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.primary)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(profile.global.frameStyle.label, style = MaterialTheme.typography.labelMedium, color = c.textPrimary)
                Text("${profile.home.widgets.count { it.visible }} widgets · Escala ${(profile.global.fontScale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
            }
        }
    }
}

@Composable
fun QuickProfileSwitcherWidget(
    activeProfileId: String,
    customProfiles: List<OrbitThemeProfile>,
    onApplyProfile: (OrbitThemeProfile) -> Unit,
    onOpenCustomization: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("PERFILES VISUALES RÁPIDOS", style = MaterialTheme.typography.labelMedium, color = c.primary)
            Text("Personalización →", style = MaterialTheme.typography.labelMedium, color = c.secondary, modifier = Modifier.clickable(onClick = onOpenCustomization).padding(4.dp))
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (OrbitPresetProfiles.builtInProfiles + customProfiles).forEach { prof ->
                OrbitFilterChip(
                    selected = prof.id == activeProfileId,
                    onClick = { onApplyProfile(prof) },
                    label = prof.name
                )
            }
        }
    }
}

@Composable
fun CollectionsPreviewWidget(
    items: List<OrbitCollectionItem>,
    onOpenAll: () -> Unit,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalOrbitAesthetic.current.colors
    OrbitPanel(contentPadding = PaddingValues(12.dp), modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("COLECCIONES (${items.size})", style = MaterialTheme.typography.labelMedium, color = c.primary)
            Text("Ver todas", style = MaterialTheme.typography.labelMedium, color = c.secondary, modifier = Modifier.clickable(onClick = onOpenAll))
        }
        if (items.isEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text("Guarda conversaciones, estilos o canciones en tus colecciones.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
        } else {
            Spacer(Modifier.height(6.dp))
            items.take(3).forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            when (item.pillar) {
                                "intelligence" -> onNavigate(ROUTE_INTELLIGENCE)
                                "atelier" -> onNavigate(ROUTE_ATELIER)
                                "music" -> onNavigate(ROUTE_MUSIC)
                                "singulus" -> onNavigate(ROUTE_SINGULUS)
                            }
                        }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${item.pillar.uppercase()} · ${item.title}", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(item.subtitle, style = MaterialTheme.typography.labelSmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val sec = ms / 1000L
    return "${sec / 60L}:${(sec % 60L).toString().padStart(2, '0')}"
}

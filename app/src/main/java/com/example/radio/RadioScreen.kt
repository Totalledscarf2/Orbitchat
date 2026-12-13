package com.example.radio

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitActionButton
import com.example.atelier.OrbitAdaptiveTextField
import com.example.atelier.OrbitDepartmentHeader
import com.example.atelier.OrbitFilterChip
import com.example.atelier.OrbitPanel

@Composable
fun RadioScreen(
    viewModel: RadioViewModel,
    modifier: Modifier = Modifier
) {
    val aesthetic = LocalOrbitAesthetic.current
    val colors = aesthetic.colors
    val accent = aesthetic.departmentAccents.music
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0=Destacadas, 1=Buscar, 2=Favoritas
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val displayedStations = if (selectedTab == 2) state.favorites else state.stations

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Spacer(Modifier.height(4.dp))
        OrbitDepartmentHeader(
            title = "ORBIT Radio",
            subtitle = "Emisoras en directo de todo el mundo",
            accent = accent,
            badge = if (state.isPlaying) "ON AIR" else "INTERNET RADIO",
            trailing = {
                IconButton(onClick = { viewModel.loadPopular() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Actualizar catálogo", tint = accent)
                }
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            OrbitFilterChip(
                selected = selectedTab == 0,
                onClick = {
                    selectedTab = 0
                    viewModel.loadPopular()
                },
                label = "Destacadas",
                accent = accent
            )
            OrbitFilterChip(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                label = "Buscar",
                accent = accent
            )
            OrbitFilterChip(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                label = "Favoritas (${state.favorites.size})",
                accent = accent
            )
        }

        if (selectedTab == 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OrbitAdaptiveTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.weight(1f),
                    placeholder = "Nombre de emisora o género",
                    singleLine = true
                )
                OrbitActionButton(
                    text = "Buscar",
                    icon = Icons.Default.Search,
                    onClick = { viewModel.searchStations(searchQuery) },
                    modifier = Modifier.height(56.dp),
                    accent = accent
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Pop", "Electronic", "Chill", "Jazz", "Latin").forEach { genre ->
                    OrbitFilterChip(
                        selected = searchQuery.equals(genre, ignoreCase = true),
                        onClick = {
                            searchQuery = genre
                            viewModel.searchStations(genre)
                        },
                        label = genre,
                        accent = accent
                    )
                }
            }
        }

        state.playingStation?.let { station ->
            OrbitPanel(accentColor = accent, frameLabel = "LIVE_SIGNAL") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Radio, contentDescription = null, tint = accent, modifier = Modifier.size(30.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("EN REPRODUCCIÓN", style = MaterialTheme.typography.labelSmall, color = accent)
                        Text(
                            station.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            listOf(station.country, station.codec, if (station.bitrate > 0) "${station.bitrate} kbps" else "")
                                .filter(String::isNotBlank).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { viewModel.togglePlayback() },
                        enabled = !state.isBuffering
                    ) {
                        Icon(
                            if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pausar" else "Continuar",
                            tint = accent
                        )
                    }
                    IconButton(onClick = { viewModel.stopPlayback() }) {
                        Icon(Icons.Default.Stop, contentDescription = "Detener", tint = colors.textSecondary)
                    }
                }
                if (state.isBuffering) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = accent)
                    Text("Conectando con la señal…", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                }
            }
        }

        state.errorMessage?.let { message ->
            OrbitPanel(accentColor = colors.secondary, compactFrame = true) {
                Text(message, color = colors.textPrimary, style = MaterialTheme.typography.bodySmall)
            }
        }

        if (state.isLoading && displayedStations.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(color = accent)
                Spacer(Modifier.height(10.dp))
                Text("Buscando señales…", color = colors.textSecondary)
            }
        } else if (displayedStations.isEmpty()) {
            OrbitPanel(modifier = Modifier.fillMaxWidth().weight(1f), accentColor = accent) {
                Icon(Icons.Default.Radio, contentDescription = null, tint = accent, modifier = Modifier.size(34.dp))
                Text(
                    if (selectedTab == 2) "Todavía no guardas emisoras favoritas." else "No hay resultados para mostrar.",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Text(
                    "Explora el catálogo, reproduce una señal y guarda tus emisoras para encontrarlas aquí.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        } else {
            if (state.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = accent)
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(displayedStations, key = { it.id }) { station ->
                    RadioStationCard(
                        station = station,
                        isFavorite = state.favorites.any { it.id == station.id },
                        isCurrent = state.playingStation?.id == station.id,
                        isPlaying = state.isPlaying,
                        accent = accent,
                        onPlay = { viewModel.playStation(station) },
                        onFavorite = { viewModel.toggleFavorite(station) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RadioStationCard(
    station: RadioStation,
    isFavorite: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    onPlay: () -> Unit,
    onFavorite: () -> Unit
) {
    val colors = LocalOrbitAesthetic.current.colors
    OrbitPanel(
        modifier = Modifier.fillMaxWidth(),
        accentColor = accent,
        onClick = onPlay,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.Radio, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    station.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    listOf(station.country, station.tags.split(",").take(2).joinToString(", "), station.codec, if (station.bitrate > 0) "${station.bitrate} kbps" else "")
                        .filter(String::isNotBlank).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onFavorite) {
                Icon(
                    if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (isFavorite) "Quitar de favoritas" else "Guardar en favoritas",
                    tint = if (isFavorite) colors.secondary else colors.textSecondary
                )
            }
            IconButton(onClick = onPlay) {
                Icon(
                    if (isCurrent && isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isCurrent && isPlaying) "Pausar emisora" else "Reproducir emisora",
                    tint = accent
                )
            }
        }
    }
}

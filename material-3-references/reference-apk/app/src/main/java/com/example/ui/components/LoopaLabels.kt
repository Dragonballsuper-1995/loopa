package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.model.ExpressivePalette
import com.example.model.MediaType
import com.example.model.ThemeMode
import com.example.model.WatchStatus

@Composable
fun mediaTypePluralLabel(type: MediaType?): String = when (type) {
    null -> stringResource(R.string.media_type_all)
    MediaType.MOVIE -> stringResource(R.string.media_type_movie)
    MediaType.TV -> stringResource(R.string.media_type_tv)
    MediaType.ANIME -> stringResource(R.string.media_type_anime)
}

@Composable
fun mediaTypeSingularLabel(type: MediaType): String = when (type) {
    MediaType.MOVIE -> stringResource(R.string.media_type_movie_singular)
    MediaType.TV -> stringResource(R.string.media_type_tv_singular)
    MediaType.ANIME -> stringResource(R.string.media_type_anime_singular)
}

@Composable
fun watchStatusLabel(status: WatchStatus): String = when (status) {
    WatchStatus.WATCHING -> stringResource(R.string.status_watching)
    WatchStatus.PLAN_TO_WATCH -> stringResource(R.string.status_plan_to_watch)
    WatchStatus.COMPLETED -> stringResource(R.string.status_completed)
    WatchStatus.ON_HOLD -> stringResource(R.string.status_on_hold)
    WatchStatus.DROPPED -> stringResource(R.string.status_dropped)
    WatchStatus.NONE -> stringResource(R.string.status_none)
}

@Composable
fun paletteLabel(palette: ExpressivePalette): String = when (palette) {
    ExpressivePalette.ELECTRIC_LAVENDER -> stringResource(R.string.palette_electric_lavender)
    ExpressivePalette.COBALT_CORAL -> stringResource(R.string.palette_cobalt_coral)
    ExpressivePalette.ACID_CARDFOLIO -> stringResource(R.string.palette_acid_cardfolio)
    ExpressivePalette.SOLAR_AMBER -> stringResource(R.string.palette_solar_amber)
    ExpressivePalette.CYAN_SURGE -> stringResource(R.string.palette_cyan_surge)
}

@Composable
fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
    ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
    ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
}

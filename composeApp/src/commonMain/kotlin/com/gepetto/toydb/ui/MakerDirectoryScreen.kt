package com.gepetto.toydb.ui

import androidx.compose.foundation.layout.PaddingValues
import club.gepetto.composeutils.GcCard
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.toArgb
import com.gepetto.toydb.utils.renderTextBitmap
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import com.gepetto.toydb.utils.resolveBitmapUri
import club.gepetto.composeutils.image.GcImage
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import club.gepetto.composeutils.GcSpacing
import club.gepetto.composeutils.sysBackgroundColor
import androidx.compose.ui.graphics.Color
import club.gepetto.composeutils.sysTextColor
import com.gepetto.toydb.database.Maker
import com.gepetto.toydb.database.ToyRepository
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import club.gepetto.composeutils.GcTheme
import toydb.composeapp.generated.resources.*

@Composable
fun MakerDirectoryScreen(
    repository: ToyRepository,
    onNavigate: (Destination) -> Unit,
    backStackLastItem: Destination? = null,
    modifier: Modifier = Modifier
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val makersList = remember(backStackLastItem) { repository.getMakers() }

    val filteredMakers = remember(makersList, searchQuery) {
        makersList.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                    it.country.contains(searchQuery, ignoreCase = true)
        }.map { maker ->
            maker to repository.getToysByMaker(maker.name).size
        }
    }

    MakerDirectoryContent(
        repository = repository,
        filteredMakers = filteredMakers,
        searchQuery = searchQuery,
        onSearchQueryChange = { searchQuery = it },
        onNavigate = onNavigate,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MakerDirectoryContent(
    repository: ToyRepository? = null,
    filteredMakers: List<Pair<Maker, Int>>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onNavigate: (Destination) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onNavigate(Destination.AddMaker) },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(Res.string.add_maker_desc))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(GcSpacing.Standard)
        ) {
            Text(
                text = stringResource(Res.string.makers_directory_title),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = sysTextColor(),
                modifier = Modifier.padding(vertical = GcSpacing.Small)
            )

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.fillMaxWidth().padding(bottom = GcSpacing.Standard),
                placeholder = { Text(stringResource(Res.string.search_placeholder_maker)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = stringResource(Res.string.search)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = stringResource(Res.string.clear))
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = sysBackgroundColor(),
                    unfocusedContainerColor = sysBackgroundColor()
                )
            )

            if (filteredMakers.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(stringResource(Res.string.no_makers_found), color = MaterialTheme.colorScheme.outline)
                }
            } else {
                BoxWithConstraints(modifier = Modifier.weight(1f)) {
                    val numOfColumns = (this.maxWidth / 180).value.toInt()
                    if (numOfColumns > 0) {
                        val columns = GridCells.Fixed(numOfColumns)
                        val localDensity = LocalDensity.current
                        var columnHeight by remember { mutableStateOf(0) }
                        var columnHeightDp by remember { mutableStateOf(0.dp) }

                        LazyVerticalGrid(
                            columns = columns,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            items(filteredMakers.size) { index ->
                                val (maker, toyCount) = filteredMakers[index]
                                val localModifier =
                                    if (columnHeight > 0) Modifier.height(columnHeightDp) else Modifier

                                MakerItemCard(
                                    repository = repository,
                                    maker = maker,
                                    toyCount = toyCount,
                                    modifier = localModifier
                                        .onGloballyPositioned {
                                            if (it.size.height > columnHeight) {
                                                columnHeight = it.size.height
                                                columnHeightDp = with(localDensity) { columnHeight.toDp() }
                                            }
                                        }
                                ) {
                                    onNavigate(Destination.MakerDetail(maker.name))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@PreviewLightDark
@Preview(name = "Landscape", widthDp = 800, heightDp = 480)
@Composable
fun MakerDirectoryContentPreview() {
    GcTheme {
        val mockMakers = listOf(
            Maker(name = "Scalextric", country = "UK"),
            Maker(name = "Slot.it", country = "Italy"),
            Maker(name = "Fly", country = "Spain")
        )
        val mockData = mockMakers.mapIndexed { index, maker -> maker to (index * 2 + 1) }
        MakerDirectoryContent(
            filteredMakers = mockData,
            searchQuery = "",
            onSearchQueryChange = {},
            onNavigate = {}
        )
    }
}

@Composable
fun MakerItemCard(
    repository: ToyRepository? = null,
    maker: Maker,
    toyCount: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val textColor = sysTextColor()
    val makerImages = remember(maker) {
        maker.bitmaps.split(" ").filter { it.trim().isNotEmpty() }
    }
    val firstImage = makerImages.firstOrNull()
    val imageTimestamp = remember(maker, firstImage) {
        if (firstImage != null) {
            val names = maker.bitmaps.split(" ").filter { it.trim().isNotEmpty() }
            val times = maker.bitmapsTimeStamp.split(" ").filter { it.trim().isNotEmpty() }
            val index = names.indexOf(firstImage)
            if (index != -1) {
                times.getOrNull(index)?.toLongOrNull() ?: 0L
            } else {
                0L
            }
        } else {
            0L
        }
    }
    val textBitmap = remember(maker.name, textColor) {
        renderTextBitmap(text = maker.name, textColor = textColor.toArgb())
    }

    GcCard(
        modifier = modifier.clickable { onClick() },
    ) {
        Row {
            SyncImage(
                repository = repository,
                isMainImage = false,
                filename = firstImage,
                fallbackBitmap = textBitmap,
                modifier = Modifier.align(Alignment.CenterVertically),
                size = 48.dp,
                cornerSize = 16.dp,
                paddingSize = 4.dp,
                timestamp = imageTimestamp,
                onClick = onClick
            )

            Column(
                modifier = Modifier
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterVertically)
            ) {
                Text(
                    text = maker.name,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = textColor,
                )
                Text(
                    text = maker.country,
                    fontSize = 12.sp,
                    color = textColor,
                )
                Text(
                    text = stringResource(Res.string.models_count, toyCount),
                    fontSize = 12.sp,
                    color = textColor.copy(alpha = 0.6f)
                )
            }
        }
    }
}

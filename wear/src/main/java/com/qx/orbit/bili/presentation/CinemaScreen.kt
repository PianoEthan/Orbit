package com.qx.orbit.bili.presentation

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.foundation.pager.HorizontalPager
import androidx.wear.compose.foundation.pager.rememberPagerState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.Dialog
import androidx.wear.compose.material3.HorizontalPageIndicator
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import com.qx.orbit.bili.R
import com.qx.orbit.bili.data.model.CinemaCategory
import com.qx.orbit.bili.data.model.CinemaSort
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.RecommendVideoCard
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import com.qx.orbit.bili.presentation.viewmodel.CinemaViewModel

@Composable
fun CinemaScreen(navController: NavHostController, viewModel: CinemaViewModel = viewModel()) {
    val currentCategory by viewModel.currentCategory.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val pagerState = rememberPagerState(
        initialPage = CinemaCategory.entries.indexOf(currentCategory),
        pageCount = { CinemaCategory.entries.size }
    )
    val focusRequesters = remember { List(CinemaCategory.entries.size) { FocusRequester() } }
    var showCategories by remember { mutableStateOf(false) }
    var showSort by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.settledPage) {
        viewModel.selectCategory(CinemaCategory.entries[pagerState.settledPage])
    }
    LaunchedEffect(currentCategory) {
        val page = CinemaCategory.entries.indexOf(currentCategory)
        if (pagerState.currentPage != page) pagerState.animateScrollToPage(page)
    }
    LaunchedEffect(pagerState.currentPage, showCategories, showSort) {
        if (!showCategories && !showSort) focusRequesters[pagerState.currentPage].requestFocus()
    }

    Box(Modifier.fillMaxSize()) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val category = CinemaCategory.entries[page]
            val state = categories.getValue(category)
            val listState = rememberTransformingLazyColumnState()
            val transformationSpec = rememberTransformationSpec()
            val isRound = LocalScreenRound.current

            LaunchedEffect(state.sort) { listState.scrollToItem(0) }

            ScreenScaffold(
                timeText = { WysTimeText() },
                scrollState = listState,
                modifier = Modifier.fillMaxSize().focusRequester(focusRequesters[page])
            ) { contentPadding ->
                TransformingLazyColumn(
                    state = listState,
                    contentPadding = contentPadding,
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState)
                ) {
                    item {
                        ListHeader(
                            modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                        ) { Text("影视 · ${category.title}", color = MaterialTheme.colorScheme.primary) }
                    }
                    item {
                        Button(
                            onClick = { showCategories = true },
                            modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            icon = { Icon(Icons.Default.KeyboardArrowDown, contentDescription = null) }
                        ) { Text("切换分类", maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    }
                    item {
                        Button(
                            onClick = { showSort = true },
                            modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            icon = { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null) }
                        ) { Text(state.sort.title, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    }

                    itemsIndexed(state.items, key = { _, card -> card.seasonId }) { index, card ->
                        if (index >= state.items.size - 3 && state.errorMessage == null) {
                            LaunchedEffect(category, state.items.size, index) { viewModel.loadMore(category) }
                        }
                        RecommendVideoCard(
                            item = card,
                            onClick = { navController.navigate("cinema_detail/${card.seasonId}") },
                            modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                        )
                    }

                    if (state.isLoading) {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) { CircularProgressIndicator(modifier = Modifier.size(24.dp)) }
                        }
                    }
                    if (state.errorMessage != null) {
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (state.items.isEmpty()) Image(
                                    painterResource(R.drawable.ic_empty22),
                                    contentDescription = null,
                                    modifier = Modifier.height(96.dp)
                                )
                                Text(
                                    state.errorMessage,
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        item {
                            Button(
                                onClick = { viewModel.retry(category) },
                                modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                                transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                            ) { Text("重试") }
                        }
                    } else if (state.items.isEmpty() && !state.isLoading) {
                        item {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Image(painterResource(R.drawable.ic_empty22), null, Modifier.height(96.dp))
                                Text(
                                    "暂无${category.title}",
                                    modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(30.dp)) }
                }
            }
        }
        HorizontalPageIndicator(
            pagerState = pagerState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    CinemaSelectionDialog(
        visible = showCategories,
        title = "影视分类",
        labels = CinemaCategory.entries.map { it.title },
        selectedIndex = CinemaCategory.entries.indexOf(currentCategory),
        onDismiss = { showCategories = false },
        onSelect = {
            viewModel.selectCategory(CinemaCategory.entries[it])
            showCategories = false
        }
    )
    CinemaSelectionDialog(
        visible = showSort,
        title = "排序方式",
        labels = CinemaSort.entries.map { it.title },
        selectedIndex = CinemaSort.entries.indexOf(categories.getValue(currentCategory).sort),
        onDismiss = { showSort = false },
        onSelect = {
            viewModel.selectSort(currentCategory, CinemaSort.entries[it])
            showSort = false
        }
    )
}

@Composable
private fun CinemaSelectionDialog(
    visible: Boolean,
    title: String,
    labels: List<String>,
    selectedIndex: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    Dialog(visible = visible, onDismissRequest = onDismiss) {
        val listState = rememberTransformingLazyColumnState()
        val transformationSpec = rememberTransformationSpec()
        val isRound = LocalScreenRound.current
        ScreenScaffold(timeText = { WysTimeText() }, scrollState = listState) { contentPadding ->
            TransformingLazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState)
            ) {
                item {
                    ListHeader(
                        modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec),
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                    ) { Text(title, color = MaterialTheme.colorScheme.primary) }
                }
                items(labels.size) { index ->
                    val isSelected = selectedIndex == index
                    Button(
                        onClick = { onSelect(index) },
                        modifier = Modifier.fillMaxWidth()
                            .adaptiveTransformedHeight(this, transformationSpec)
                            .semantics { selected = isSelected },
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        ),
                        icon = if (isSelected) ({ Icon(Icons.Default.Check, contentDescription = null) }) else null
                    ) { Text(labels[index], maxLines = 2, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    }
}

package com.ayush.docshift.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun FeatureGuideScreen(onBack: () -> Unit) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = featureGuideSections.asSequence().flatMap { it.lessons.asSequence() }
        .firstOrNull { it.id == selectedId }
    val indexState = rememberLazyListState()
    val goBack = { if (selectedId != null) selectedId = null else onBack() }
    BackHandler(selected != null) { selectedId = null }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            Box(Modifier.statusBarsPadding()) {
                DocShiftHeader(selected?.title ?: "DocShift guide",
                    subtitle = if (selected == null) "Learn how to use every tool" else null,
                    onBack = goBack)
            }
        }
    ) { padding ->
        if (selected == null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                state = indexState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(featureGuideSections, key = { it.title }) { section ->
                    SectionCard(section.title) {
                        section.lessons.forEachIndexed { index, lesson ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                Modifier.fillMaxWidth().clickable { selectedId = lesson.id }.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(lesson.title, fontWeight = FontWeight.SemiBold)
                                    Text(lesson.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        } else {
            key(selected.id) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SectionCard {
                            Text(selected.summary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            selected.steps.forEachIndexed { index, instruction ->
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("${index + 1}.", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    Text(instruction, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                    }
                    selected.demo?.let { demo ->
                        item {
                            SectionCard("Gesture demonstration") {
                                GesturePreview(demo)
                            }
                        }
                    }
                    selected.tip?.let { tip ->
                        item {
                            SectionCard("Good to know") {
                                Text(tip, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    item { SecondaryAction("Back to all tutorials") { selectedId = null } }
                }
            }
        }
    }
}

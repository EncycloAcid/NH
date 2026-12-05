package com.nh.hoopscoach.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Today's two halves: your own day (games, decisions, health, story) and everything around the league. */
@Composable
fun TodayTabs(vm: GameViewModel) {
    Spacer(Modifier.height(6.dp))
    Segmented(listOf("For you", "Around the league"), vm.todayTab.coerceIn(0, 1), { vm.todayTab = it })
    Spacer(Modifier.height(2.dp))
}

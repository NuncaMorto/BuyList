package com.buylist.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.buylist.app.domain.BuyListRepository
import com.buylist.app.domain.SharedLinkHolder

@Composable
fun BuyListAppRoot(
    repository: BuyListRepository,
    sharedLinkHolder: SharedLinkHolder,
) {
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(contentAlignment = Alignment.Center) {
                Text(text = "BuyList")
            }
        }
    }
}

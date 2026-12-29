package com.example.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.LocalRoomColors
import com.example.ui.theme.RoomPaint

/** A person in a list: their photo or initials on a tag cut like the ones on the wall. */
@Composable
fun PersonTag(name: String, photoUrl: String = "", size: Dp = 44.dp) {
    val night = LocalRoomColors.current.dark
    val palette = listOf(RoomPaint.TomatoDeep, RoomPaint.Marigold, RoomPaint.Sky, if (night) RoomPaint.White else RoomPaint.Maroon)
    val color = palette[name.hashCode().mod(palette.size)]
    Box(
        Modifier
            .size(size)
            .clip(CutCornerShape(topStart = size * .24f, topEnd = size * .24f))
            .background(color)
            // The name is always written next to it.
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center
    ) {
        Text(
            initialsOf(name),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = with(LocalDensity.current) { (size * .34f).toSp() }),
            color = inkOn(color),
            maxLines = 1
        )
        if (photoUrl.startsWith("http")) {
            AsyncImage(model = photoUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

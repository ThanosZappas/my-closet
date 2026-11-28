package com.mycloset.ui.closet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mycloset.R
import com.mycloset.data.model.OutfitSummary
import com.mycloset.ui.common.formatStars
import com.mycloset.ui.common.metaLine
import com.mycloset.ui.components.GlassIconButton
import com.mycloset.ui.components.OutfitPhoto
import com.mycloset.ui.components.pressable
import com.mycloset.ui.components.sharedPhoto
import com.mycloset.ui.components.softShadow
import com.mycloset.ui.theme.ClosetTheme
import com.mycloset.ui.theme.ClosetType

@Composable
fun OutfitCard(
    outfit: OutfitSummary,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = ClosetTheme.colors
    val shape = RoundedCornerShape(22.dp)
    Column(modifier.pressable(scaleDown = 0.97f, onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .softShadow(shape, 12.dp)
                .sharedPhoto(outfit.id)
                .clip(shape)
                .background(c.card),
        ) {
            OutfitPhoto(outfit.coverFile, Modifier.fillMaxSize(), thumbnail = true)
            GlassIconButton(
                icon = if (outfit.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = stringResource(if (outfit.favorite) R.string.favorite_remove else R.string.favorite_add),
                onClick = onToggleFavorite,
                size = 32.dp,
                tint = if (outfit.favorite) c.heart else Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(9.dp),
            )
            if (outfit.wornCount > 0) {
                Row(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(9.dp)
                        .height(24.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.34f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(Icons.Rounded.Repeat, null, tint = Color.White, modifier = Modifier.size(12.dp))
                    Text(stringResource(R.string.worn_times_short, outfit.wornCount), style = ClosetType.caption.copy(color = Color.White))
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                outfit.name.ifBlank { stringResource(R.string.outfit_untitled) },
                style = ClosetType.cardTitle,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (outfit.rating > 0) {
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Rounded.Star, null, tint = c.star, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(2.dp))
                Text(formatStars(outfit.rating), style = ClosetType.caption, color = c.text2)
            }
        }
        val meta = metaLine(outfit.seasons, outfit.occasions)
        if (meta.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(meta, style = ClosetType.caption, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

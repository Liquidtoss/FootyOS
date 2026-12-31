package app.footyos.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** How much of the screen's bottom the bar's own row takes, above the phone's gesture area. */
val TabBarHeight = 80.dp

/** One entry of the [TabBar]. */
class TabItem(val label: String, val icon: ImageVector)

/**
 * The app's bottom bar: a row of [items] on glass, the one at [selected] marked in ink. A tap
 * calls [onSelect], also on the entry that is already selected. Nothing in it animates, so
 * the mark is on the new entry in the same frame. The glass runs on under the phone's gesture
 * area. Put the bar in the front of a [GlassHost], and keep [blur] off to get the solid bar
 * that phones before Android 12 show.
 */
@Composable
fun TabBar(
    items: List<TabItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    blur: Boolean = Build.VERSION.SDK_INT >= 31,
) {
    val colors = LocalFootyColors.current
    Glass(modifier.fillMaxWidth(), blur = blur) {
        // A hairline along the top, so the bar has an edge over a page of its own color.
        val edge = Modifier.drawBehind { drawRect(colors.line, size = Size(size.width, 1.dp.toPx())) }
        Row(edge.navigationBarsPadding().height(TabBarHeight).padding(horizontal = Space.x16).selectableGroup()) {
            items.forEachIndexed { index, item ->
                Entry(item, index == selected, { onSelect(index) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Entry(item: TabItem, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = LocalFootyColors.current
    val touches = remember { MutableInteractionSource() }
    val focused by touches.collectIsFocusedAsState()
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier
            .fillMaxHeight()
            .clip(shape)
            .then(if (focused) Modifier.border(Space.x4, colors.ink, shape) else Modifier)
            // No ripple and no change of size: the mark moving over is the answer to the tap.
            .selectable(selected, interactionSource = touches, indication = null, role = Role.Tab, onClick = onClick)
            .padding(top = Space.x8),
        verticalArrangement = Arrangement.spacedBy(Space.x4),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(width = MarkWidth, height = Space.x32).background(if (selected) colors.ink else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(item.icon, contentDescription = null, modifier = Modifier.size(Space.x24), tint = if (selected) colors.ground else colors.mute)
        }
        Text(
            item.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (selected) colors.ink else colors.mute,
            maxLines = 1,
        )
    }
}

private val MarkWidth = 56.dp

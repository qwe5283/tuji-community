package com.xiaohongshu.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xiaohongshu.app.R
import com.xiaohongshu.app.core.design.Dimens
import com.xiaohongshu.app.core.design.XhsColor
import com.xiaohongshu.app.core.design.XhsType
import com.xiaohongshu.app.core.util.Formatters
import com.xiaohongshu.app.domain.model.Note

@Composable
fun WaterfallCard(
    note: Note,
    onNoteClick: (Note) -> Unit,
    onAuthorClick: (Long) -> Unit,
    onLikeClick: (Note) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusCard))
            .background(XhsColor.Bg)
            .clickable { onNoteClick(note) },
    ) {

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(note.coverRatio)
                .clip(RoundedCornerShape(Dimens.radiusCard)),
        ) {
            XhsAsyncImage(
                url = note.coverUrl.ifBlank { note.images.firstOrNull()?.url.orEmpty() },
                modifier = Modifier.fillMaxWidth(),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            )
        }

        if (note.title.isNotBlank()) {
            Text(
                text = note.title,
                style = XhsType.body,
                color = XhsColor.Text1,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(
                    start = Dimens.cardInnerPadding,
                    end = Dimens.cardInnerPadding,
                    top = Dimens.s8,
                ),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(horizontal = Dimens.cardInnerPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            XhsAvatar(
                url = note.authorAvatar,
                size = Dimens.avatarCard,
                modifier = Modifier.clickable { onAuthorClick(note.authorId) },
            )
            Spacer(modifier = Modifier.width(Dimens.s8))
            Text(
                text = note.authorLabel,
                style = XhsType.cardFooter,
                color = XhsColor.Text2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onAuthorClick(note.authorId) },
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.clickable { onLikeClick(note) },
            ) {
                Icon(
                    painter = painterResource(
                        if (note.liked) R.drawable.ic_heart_filled else R.drawable.ic_heart,
                    ),
                    contentDescription = if (note.liked) "取消点赞" else "点赞",
                    tint = if (note.liked) XhsColor.Red else XhsColor.Text2,
                    modifier = Modifier.size(Dimens.icon16),
                )
                Text(
                    text = if (note.likeCount > 0) Formatters.formatCount(note.likeCount) else "赞",
                    style = XhsType.cardFooter,
                    color = XhsColor.Text2,
                    maxLines = 1,
                )
            }
        }
        Spacer(modifier = Modifier.height(Dimens.s4))
    }
}

@Composable
fun PostWaterfall(
    notes: List<Note>,
    listState: LazyStaggeredGridState,
    onNoteClick: (Note) -> Unit,
    onAuthorClick: (Long) -> Unit,
    onLikeClick: (Note) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(
        start = Dimens.waterfallMargin,
        end = Dimens.waterfallMargin,
        top = Dimens.waterfallMargin,
        bottom = Dimens.waterfallMargin,
    ),
    header: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
) {
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        verticalItemSpacing = Dimens.waterfallGap,
        horizontalArrangement = Arrangement.spacedBy(Dimens.waterfallGap),
    ) {
        if (header != null) {
            item(span = androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan.FullLine) {
                header()
            }
        }
        items(items = notes, key = { it.id }) { note ->
            WaterfallCard(
                note = note,
                onNoteClick = onNoteClick,
                onAuthorClick = onAuthorClick,
                onLikeClick = onLikeClick,
            )
        }
        if (footer != null) {
            item(span = androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan.FullLine) {
                footer()
            }
        }
    }
}

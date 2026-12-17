package com.xiaohongshu.app.core.design

import androidx.compose.ui.unit.dp

object Dimens {

    val s0 = 0.dp
    val s4 = 4.dp
    val s8 = 8.dp
    val s12 = 12.dp
    val s16 = 16.dp
    val s24 = 24.dp
    val s32 = 32.dp

    val pagePadding = 16.dp

    val authPagePadding = 48.dp

    val cardInnerPadding = 12.dp

    val topBar = 44.dp

    val topBarTabUnderlineWidth = 28.dp

    val tabUnderlineHeight = 2.dp

    val channelBar = 36.dp

    val profileSegmentBar = 44.dp

    val commentPanelTabBar = 44.dp

    val detailBar = 56.dp

    val msgInputBar = 48.dp

    val bottomBar = 45.dp

    val channelFadeWidth = 60.dp
    val channelFadeArrow = 16.dp

    val plusButtonWidth = 52.dp
    val plusButtonHeight = 36.dp
    val plusButtonRadius = 12.dp

    val waterfallMargin = 4.dp
    val waterfallGap = 4.dp
    val followingAuthorItemWidth = 60.dp

    val radiusCard = 8.dp

    val radiusCommonBtn = 8.dp

    val radiusSearchBar = 16.dp

    val radiusMsgInputBar = 12.dp

    val radiusSheet = 12.dp

    val radiusPill = 999.dp

    val illustrationSize = 120.dp

    val avatarCard = 18.dp   // 卡片脚栏
    val avatarComment = 36.dp
    val avatarDetailAuthor = 36.dp
    val avatarFollowingAuthor = 44.dp
    val avatarConversation = 48.dp
    val avatarProfile = 72.dp
    val avatarBorderWidthPx = 2f

    val avatarReply = 24.dp

    val icon12 = 12.dp
    val icon16 = 16.dp
    val icon20 = 20.dp
    val icon24 = 24.dp

    val iconInteract = 30.dp

    val iconCommentLike = 26.dp

    val minTouchTarget = 44.dp

    val inputPillDetail = 40.dp
    val chatSendSize = 48.dp
    val inputSearch = 44.dp

    val buttonFollow = 28.dp

    val buttonSendWidth = 64.dp
    val buttonSendHeight = 40.dp

    val chipFilter = 28.dp

    val chipHistory = 32.dp

    val chipSuggestion = 44.dp

    val expandRepliesRow = 32.dp

    val publishSheetRow = 72.dp
    val publishSheetGap = 8.dp
    val publishSheetCancel = 56.dp
    val publishSheetTotal = 280.dp

    val compactButtonHeight = 32.dp

    val rowConversation = 72.dp

    val rowEditProfile = 48.dp

    val rowEditBackground = 40.dp

    val rowDrawer = 52.dp

    val rowCommentMin = 80.dp

    val carouselDot = 5.dp
    val carouselDotGap = 4.dp

    val unreadDot = 8.dp

    val badgeHeight = 16.dp
    val badgeMinWidth = 16.dp

    val hairline = 0.6.dp

    val entryCardHeight = 104.dp
    val entryRegionHeight = 112.dp

    val entryIconBox = 48.dp
    val entryIconRadius = 14.dp

    val profileHeaderImage = 282.dp

    val profileMenuIcon = 24.dp
    val profileEditPillWidth = 93.dp
    val profileEditPillHeight = 26.dp
    val profileTopIconGap = 8.dp

    val profileAvatarOffsetX = 2.dp
    val profileAvatarOffsetY = 78.dp

    val profileStatsRow = 24.dp
    val profileBioRow = 26.dp
    val genderChipWidth = 30.dp
    val genderChipHeight = 20.dp

    val segmentItemNarrow = 64.dp
    val segmentItemWide = 60.dp
    val segmentIcon = 18.dp
    val segmentSearchBox = 44.dp

    val editLabelWidth = 89.dp
    val editLabelStart = 32.dp
    val editValueStart = 137.dp

    val drawerWidth = 308.dp
    val drawerItemWidth = 284.dp
    val drawerIconStart = 28.dp
    val drawerTextStart = 64.dp
    val drawerGroupGap = 8.dp
    val drawerGridCell = 72.dp

    const val RATIO_WIDE = 4f / 3f
    const val RATIO_TALL = 3f / 4f

    const val RATIO_DETAIL_IMAGE = 3f / 4f

    const val RATIO_TEXT_IMAGE = 2f / 3f

    val detailContentPadding = 15.1.dp

    val pageBadgeInset = 13.dp

    val pageBadgeRadius = 2.dp

    val commentAvatarStart = 15.dp
    val commentContentStart = 61.dp

    val replyAvatarStart = 90.dp
    val replyContentStart = 124.dp

    val commentMetaRow = 20.dp

    val commentPanelInputRow = 52.dp

}

object Waterfall {

    fun cardWidth(screenWidthDp: Float): Float = (screenWidthDp - 12f) / 2f

    fun entryCardWidth(screenWidthDp: Float): Float = (screenWidthDp - 32f) / 3f
}

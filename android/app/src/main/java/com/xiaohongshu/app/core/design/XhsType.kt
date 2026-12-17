package com.xiaohongshu.app.core.design

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object XhsType {

    private val Normal = FontWeight.Normal
    private val Emphasis = FontWeight.SemiBold

    fun s(size: Int, emphasis: Boolean = false): TextStyle = TextStyle(
        fontSize = size.sp,
        fontWeight = if (emphasis) Emphasis else Normal,
    )

    val badge = s(11)
    val captionSub = s(11)

    val cardFooter = s(12)
    val followingAuthorNickname = s(12)
    val pageIndicator = s(12)

    val meta = s(13)
    val metaBold = s(13, emphasis = true)

    val tabSelected = s(14, emphasis = true)
    val tabUnselected = s(14)
    val body = s(14)
    val comment = s(14)
    val topBarNickname = s(14)
    val inputPlaceholder = s(14)

    val listTitle = s(15)
    val segment = s(15)
    val searchEntry = s(15)

    val detailTitle = s(16, emphasis = true)
    val sectionTitle = s(16, emphasis = true)

    val commentName = s(17)

    val pageTitle = s(17, emphasis = true)

    val bottomTabUnselected = s(16)
    val bottomTabSelected = s(17, emphasis = true)

    val topBarTabSelected = s(16, emphasis = true)
    val topBarTabUnselected = s(16)
    val sheetRow = s(17)

    val profileNickname = s(17, emphasis = true)

    val countEmphasis = s(17, emphasis = true)
    val buttonLabel = s(16)
    val buttonLabelSmall = s(13)
}

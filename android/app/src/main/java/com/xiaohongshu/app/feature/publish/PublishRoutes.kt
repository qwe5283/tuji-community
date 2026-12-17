package com.xiaohongshu.app.feature.publish

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed
import com.xiaohongshu.app.R
import com.xiaohongshu.app.core.design.Dimens
import com.xiaohongshu.app.core.design.XhsColor
import com.xiaohongshu.app.core.design.XhsType
import com.xiaohongshu.app.core.publish.DraftMedia
import com.xiaohongshu.app.core.publish.PublishDraft
import com.xiaohongshu.app.core.ui.SheetAction
import com.xiaohongshu.app.core.ui.XhsActionSheet
import com.xiaohongshu.app.core.ui.XhsConfirmSheet
import com.xiaohongshu.app.core.ui.XhsIconButton
import com.xiaohongshu.app.core.ui.XhsPublishButton
import com.xiaohongshu.app.core.ui.XhsTopBar
import com.xiaohongshu.app.di.LocalAppContainer
import com.xiaohongshu.app.di.appViewModel
import com.xiaohongshu.app.navigation.AppNavigator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val ActionGallery = "gallery"
private const val ActionCamera = "capture"

private val PublishEntryActions = listOf(
    SheetAction(label = "从相册选择", key = ActionGallery),
    SheetAction(label = "拍摄", key = ActionCamera),
)

@Composable
fun PublishEntrySheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    navigator: AppNavigator,
) {
    val container = LocalAppContainer.current
    val session by container.sessionManager.state.collectAsStateWithLifecycle()
    val draft = container.publishDraft
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()

    LaunchedEffect(visible, session.loggedIn) {
        if (visible && !session.loggedIn) onDismiss()
    }

    val acquisition = rememberMediaAcquisition(
        onAcquired = { items ->
            scope.launch {
                // 系统相机可能在首页恢复前就返回结果，进程重建时还需等登录态恢复。
                val restored = container.sessionManager.state.first { it.validated }
                if (!restored.loggedIn) return@launch
                lifecycle.withResumed {
                    if (container.sessionManager.currentUserId != restored.user.id) return@withResumed
                    draft.reset()
                    val result = draft.acceptImages(items)
                    if (result.imageOverflow) container.toastController.show(MsgImageLimit)
                    if (result.accepted > 0) {
                        onDismiss()
                        navigator.toPublishForm()
                    }
                }
            }
        },
        onFailure = { container.toastController.show(it) },
    )

    XhsActionSheet(
        visible = visible,
        actions = PublishEntryActions,
        onAction = { action ->
            when {
                !session.loggedIn -> onDismiss()

                action.key == ActionGallery -> acquisition.pickFromGallery()

                action.key == ActionCamera -> acquisition.takePhoto()

            }
        },
        onDismiss = onDismiss,
    )
}

private val BodyFieldMinHeight: Dp = Dimens.s32 * 3

@Composable
fun PublishFormRoute(navigator: AppNavigator) {
    val container = LocalAppContainer.current
    val vm: PublishViewModel = appViewModel {
        PublishViewModel(
            draft = it.publishDraft,
            uploads = it.uploadRepository,
            posts = it.postRepository,
            toasts = it.toastController,
        )
    }
    val submitting by vm.submitting.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()

    val media = vm.media.toList()

    LaunchedEffect(error) {
        if (error.isNotEmpty()) {
            container.toastController.show(error)
            vm.clearError()
        }
    }

    val acquisition = rememberMediaAcquisition(
        onAcquired = vm::onMediaAcquired,
        onFailure = { container.toastController.show(it) },
    )

    PublishFormScreen(
        title = vm.title,
        content = vm.content,
        media = media,
        submitting = submitting,
        showDiscardConfirm = vm.showDiscardConfirm,
        showAddMediaSheet = vm.showAddMediaSheet,
        onTitleChange = vm::onTitleChange,
        onContentChange = vm::onContentChange,
        onRemoveMedia = vm::removeMedia,
        onAddMediaClick = vm::openAddMediaSheet,
        onAddMediaDismiss = vm::dismissAddMediaSheet,
        onPickFromGallery = {
            vm.dismissAddMediaSheet()
            acquisition.pickFromGallery()
        },
        onTakePhoto = {
            vm.dismissAddMediaSheet()
            acquisition.takePhoto()
        },
        onBack = vm::onBackPressed,

        onPublish = { vm.submit(onSuccess = navigator::toMain) },

        onDiscardConfirm = {
            vm.discardDraft()
            navigator.toMain()
        },
        onDiscardDismiss = vm::dismissDiscardConfirm,
    )
}

@Composable
private fun PublishFormScreen(
    title: String,
    content: String,
    media: List<DraftMedia>,
    submitting: Boolean,
    showDiscardConfirm: Boolean,
    showAddMediaSheet: Boolean,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onRemoveMedia: (Int) -> Unit,
    onAddMediaClick: () -> Unit,
    onAddMediaDismiss: () -> Unit,
    onPickFromGallery: () -> Unit,
    onTakePhoto: () -> Unit,
    onBack: () -> Unit,
    onPublish: () -> Unit,
    onDiscardConfirm: () -> Unit,
    onDiscardDismiss: () -> Unit,
) {

    BackHandler {
        when {
            submitting -> Unit
            showAddMediaSheet -> onAddMediaDismiss()
            showDiscardConfirm -> onDiscardDismiss()
            else -> onBack()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(XhsColor.Bg)) {
        Column(modifier = Modifier.fillMaxSize()) {

            XhsTopBar(
                title = "发布笔记",
                navigationIcon = {
                    XhsIconButton(
                        iconRes = R.drawable.ic_chevron_left,

                        onClick = { if (!submitting) onBack() },
                        tint = if (submitting) XhsColor.Text3 else XhsColor.Text1,
                        contentDescription = "返回",
                    )
                },
                actions = {
                    XhsPublishButton(
                        onClick = onPublish,
                        enabled = !submitting,
                        loading = submitting,
                    )
                },
            )

                MediaStrip(
                    media = media,
                    onRemove = onRemoveMedia,
                    onAdd = onAddMediaClick,
                    editable = !submitting,
                )

            Column(
                modifier = Modifier.padding(
                    horizontal = Dimens.pagePadding,
                    vertical = Dimens.s8,
                ),
            ) {
                PublishFieldLabel("标题 *")
                Spacer(modifier = Modifier.height(Dimens.s4))
                PublishField(
                    value = title,
                    onValueChange = onTitleChange,
                    placeholder = "输入标题（必填）",
                )
                Spacer(modifier = Modifier.height(Dimens.s4))

                PublishCounter(current = title.length, max = PublishDraft.MAX_TITLE)

                Spacer(modifier = Modifier.height(Dimens.s12))

                PublishFieldLabel("正文")
                Spacer(modifier = Modifier.height(Dimens.s4))
                PublishField(
                    value = content,
                    onValueChange = onContentChange,
                    placeholder = "分享你的想法...",
                    minHeight = BodyFieldMinHeight,
                    maxLength = PublishDraft.MAX_CONTENT,
                )
                Spacer(modifier = Modifier.height(Dimens.s4))
                PublishCounter(current = content.length, max = PublishDraft.MAX_CONTENT)
            }
        }

        XhsActionSheet(
            visible = showAddMediaSheet,
            actions = PublishEntryActions,
            onAction = { action ->
                when (action.key) {
                    ActionGallery -> onPickFromGallery()
                    ActionCamera -> onTakePhoto()
                }
            },
            onDismiss = onAddMediaDismiss,
        )

        XhsConfirmSheet(
            visible = showDiscardConfirm,
            message = "草稿将丢失，确认放弃发布吗？",
            confirmText = "放弃",
            confirmColor = XhsColor.Danger,
            cancelText = "取消",
            onConfirm = onDiscardConfirm,
            onDismiss = onDiscardDismiss,
        )
    }
}

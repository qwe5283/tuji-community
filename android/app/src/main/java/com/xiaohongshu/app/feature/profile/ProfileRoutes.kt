package com.xiaohongshu.app.feature.profile

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xiaohongshu.app.core.design.XhsColor
import com.xiaohongshu.app.core.net.onFailure
import com.xiaohongshu.app.core.net.onOk
import com.xiaohongshu.app.core.net.userMessage
import com.xiaohongshu.app.core.ui.SheetAction
import com.xiaohongshu.app.core.ui.XhsActionSheet
import com.xiaohongshu.app.core.ui.XhsOverlayInputBar
import com.xiaohongshu.app.di.LocalAppContainer
import com.xiaohongshu.app.di.appViewModel
import com.xiaohongshu.app.navigation.AppNavigator
import kotlinx.coroutines.launch

@Composable
fun MyProfileRoute(navigator: AppNavigator, onOpenDrawer: () -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val vm: MyProfileViewModel = appViewModel {
        MyProfileViewModel(
            posts = it.postRepository,
            session = it.sessionManager,
            interactions = it.interactionStore,
            toasts = it.toastController,
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val session by container.sessionManager.state.collectAsStateWithLifecycle()

    LaunchedEffect(session.user.id, session.loggedIn) { if (session.loggedIn) vm.refreshUser() }

    ProfileScreen(
        state = state,
        presentation = ProfilePresentation.TAB_ROOT,
        loggedIn = session.loggedIn,

        onLeftAction = { if (session.loggedIn) onOpenDrawer() else navigator.toLogin() },
        onEditProfile = {
            if (session.loggedIn) navigator.toEditProfile() else navigator.toLogin()
        },
        onCopyRedId = { copyToClipboard(context, container, "图记号", state.user.displayRedId) },
        onTabSelect = vm::selectTab,
        onNoteClick = navigator::toNoteDetail,
        onAuthorClick = navigator::toUserProfile,

        onLikeClick = { note ->
            if (!container.loginGate.runOrDefer { vm.toggleLike(note.id) }) navigator.toLogin()
        },
        onRetry = vm::retry,
        onLogin = navigator::toLogin,
        listFor = vm::listOf,
        gridFor = vm::gridFor,
    )
}

@Composable
fun UserProfileRoute(
    navigator: AppNavigator,
    userId: Long,
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current

    val vm: UserProfileViewModel = appViewModel(key = "user-profile-$userId") {
        UserProfileViewModel(
            userId = userId,
            posts = it.postRepository,
            follow = it.followRepository,
            users = it.userRepository,
            session = it.sessionManager,
            interactions = it.interactionStore,
            toasts = it.toastController,
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val session by container.sessionManager.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    LaunchedEffect(userId, session.user.id) { vm.loadAuthor() }

    ProfileScreen(
        state = state,
        presentation = ProfilePresentation.PUSHED,
        loggedIn = session.loggedIn,
        onLeftAction = navigator::back,

        onEditProfile = navigator::toEditProfile,
        onCopyRedId = { copyToClipboard(context, container, "图记号", state.user.displayRedId) },
        onFollowToggle = {

            if (!container.loginGate.runOrDefer { vm.toggleFollow() }) navigator.toLogin()
        },
        onMessageClick = {

            if (!container.loginGate.runOrDefer {
                scope.launch {
                    container.chatRepository.ensureConversation(userId)
                        .onOk { conversation ->
                            navigator.toChat(
                                conversationId = conversation.id,
                                peerId = conversation.peerId,
                                peerNickname = conversation.peerNickname,
                                peerAvatar = conversation.peerAvatar,
                            )
                        }
                        .onFailure { container.toastController.show(it.userMessage()) }
                }
            }) {
                navigator.toLogin()
            }
        },
        onTabSelect = vm::selectTab,
        onNoteClick = navigator::toNoteDetail,
        onAuthorClick = navigator::toUserProfile,
        onLikeClick = { note ->
            if (!container.loginGate.runOrDefer { vm.toggleLike(note.id) }) navigator.toLogin()
        },
        onRetry = vm::retry,
        onLogin = navigator::toLogin,
        listFor = vm::listOf,
        gridFor = vm::gridFor,
    )
}

private val GenderOptions: List<SheetAction> = listOf(
    SheetAction(label = "男", key = GENDER_MALE.toString()),
    SheetAction(label = "女", key = GENDER_FEMALE.toString()),
    SheetAction(label = "保密", key = GENDER_UNKNOWN.toString()),
)

private enum class EditImageTarget { AVATAR, BACKGROUND }

@Composable
fun EditProfileRoute(navigator: AppNavigator) {
    val container = LocalAppContainer.current
    val vm: EditProfileViewModel = appViewModel {
        EditProfileViewModel(
            session = it.sessionManager,
            uploads = it.uploadRepository,
            toasts = it.toastController,
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()

    var activeField by remember { mutableStateOf<EditField?>(null) }

    var retainedText by remember { mutableStateOf("") }
    var genderSheet by remember { mutableStateOf(false) }
    var imageTarget by remember { mutableStateOf(EditImageTarget.AVATAR) }

    val picker = rememberProfileImagePicker(
        onPicked = { path ->
            when (imageTarget) {
                EditImageTarget.AVATAR -> vm.updateAvatar(path)
                EditImageTarget.BACKGROUND -> vm.updateBackground(path)
            }
        },
        onFailure = { message -> container.toastController.show(message) },
    )

    BackHandler(enabled = state.saving) { }

    val field = activeField
    EditProfileScreen(
        state = state,
        onBack = { if (!state.saving) navigator.back() },
        onSave = { vm.save(onSuccess = navigator::back) },
        onFieldClick = { target ->
            retainedText = ""
            activeField = target
        },
        onGenderClick = { genderSheet = true },
        onAvatarClick = {
            imageTarget = EditImageTarget.AVATAR
            picker.pickAvatar()
        },
        onBackgroundClick = {
            imageTarget = EditImageTarget.BACKGROUND
            picker.pickBackground()
        },
    )

    XhsOverlayInputBar(
        visible = field != null,
        placeholder = field?.placeholder.orEmpty(),
        initialText = retainedText.ifEmpty {
            field?.let { state.draft.valueOf(it) }.orEmpty()
        },
        maxLength = field?.maxLength,
        singleLine = true,

        dismissOnKeyboardHide = true,
        onDismiss = {
            activeField = null
            retainedText = ""
        },
        onSend = { text ->
            val target = field
            if (target == null) {
                activeField = null
            } else {
                val error = validateField(target, text)
                if (error != null) {

                    container.toastController.show(error)
                    retainedText = text
                } else {
                    vm.updateField(target, text)
                    retainedText = ""
                    activeField = null
                }
            }
        },
    )

    XhsActionSheet(
        visible = genderSheet,
        actions = GenderOptions,
        onAction = { action ->
            action.key.toIntOrNull()?.let(vm::updateGender)
            genderSheet = false
        },
        onDismiss = { genderSheet = false },
    )
}

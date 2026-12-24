package com.echinese.feature.profile.me

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.ProfileVisibility
import com.echinese.core.data.api.UserProfile
import com.echinese.core.designsystem.components.basic.AvatarImage
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 「我的」页已登录用户完整资料编辑面板（REQ-016）：
 * - 点击头像或「更换头像」选图并上传至 `/v1/me/avatar` + 落库；
 * - 支持编辑昵称、用户名、个人简介、国家/地区代码与主页可见性（`PATCH /v1/me/profile`）。
 */
@Composable
internal fun ProfileEditSheet(
    displayName: String,
    email: String,
    avatarUrl: String? = null,
    profile: UserProfile = UserProfile(),
    busy: Boolean = false,
    uploadingAvatar: Boolean = false,
    onPickAvatar: () -> Unit = {},
    onSave: (original: ProfileDraft, draft: ProfileDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val initial = remember(displayName, profile) {
        ProfileDraft(
            displayName = displayName,
            username = profile.username,
            bio = profile.bio,
            countryCode = profile.countryCode.orEmpty(),
            visibility = profile.visibility,
        )
    }
    var nameDraft by remember(initial) { mutableStateOf(initial.displayName) }
    var usernameDraft by remember(initial) { mutableStateOf(initial.username) }
    var bioDraft by remember(initial) { mutableStateOf(initial.bio) }
    var countryDraft by remember(initial) { mutableStateOf(initial.countryCode) }
    var visibilityDraft by remember(initial) { mutableStateOf(initial.visibility) }

    val trimmedName = nameDraft.trim()
    val working = busy || uploadingAvatar
    val initialChar = trimmedName.ifBlank { displayName.ifBlank { "?" } }

    BottomSheet(onDismiss = { if (!working) onDismiss() }) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EText(text = s["profile.v6.edit.title"], style = TextStyles.H2, color = t.colors.ink)

            // 头像预览与更换入口
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            ) {
                AvatarImage(
                    url = avatarUrl,
                    initial = initialChar,
                    size = EditAvatarSize,
                    contentDescription = s["profile.v6.edit.avatar.change"],
                    modifier = Modifier.clickable(enabled = !working, onClick = onPickAvatar),
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallButton(
                        text = if (uploadingAvatar) {
                            s["profile.v6.edit.avatar.uploading"]
                        } else {
                            s["profile.v6.edit.avatar.change"]
                        },
                        onClick = { if (!working) onPickAvatar() },
                        primary = true,
                    )
                    if (email.isNotBlank()) {
                        EText(text = email, style = TextStyles.Micro, color = t.colors.muted, maxLines = 1)
                    }
                }
            }

            ProfileFieldBlock(label = s["profile.v6.edit.name"]) {
                ETextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it.take(MAX_NAME_LEN) },
                    placeholder = s["profile.v6.edit.name_hint"],
                    enabled = !working,
                )
            }

            ProfileFieldBlock(label = s["profile.v6.edit.username"]) {
                ETextField(
                    value = usernameDraft,
                    onValueChange = { value ->
                        usernameDraft = value.lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '_' }
                            .take(MAX_USERNAME_LEN)
                    },
                    placeholder = s["profile.v6.edit.username_hint"],
                    enabled = !working,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EText(text = s["profile.v6.edit.bio"], style = TextStyles.Micro, color = t.colors.muted)
                    EText(
                        text = s.format("profile.v6.edit.bio_count", bioDraft.length),
                        style = TextStyles.Micro,
                        color = t.colors.muted,
                    )
                }
                ETextField(
                    value = bioDraft,
                    onValueChange = { bioDraft = it.take(MAX_BIO_LEN) },
                    placeholder = s["profile.v6.edit.bio_hint"],
                    enabled = !working,
                )
            }

            ProfileFieldBlock(label = s["profile.v6.edit.country"]) {
                Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                    COMMON_COUNTRIES.forEach { code ->
                        Chip(
                            text = code,
                            tone = if (countryDraft.equals(code, ignoreCase = true)) ChipTone.Brand else ChipTone.Grey,
                            onClick = { if (!working) countryDraft = if (countryDraft == code) "" else code },
                        )
                    }
                }
                ETextField(
                    value = countryDraft,
                    onValueChange = { value ->
                        countryDraft = value.uppercase().filter { it in 'A'..'Z' }.take(2)
                    },
                    placeholder = s["profile.v6.edit.country_hint"],
                    enabled = !working,
                )
            }

            ProfileFieldBlock(label = s["profile.v6.edit.visibility"]) {
                Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                    ProfileVisibility.entries.forEach { option ->
                        val labelKey = when (option) {
                            ProfileVisibility.Private -> "profile.v6.edit.visibility.private"
                            ProfileVisibility.Followers -> "profile.v6.edit.visibility.followers"
                            ProfileVisibility.Public -> "profile.v6.edit.visibility.public"
                        }
                        Chip(
                            text = s[labelKey],
                            tone = if (visibilityDraft == option) ChipTone.Brand else ChipTone.Grey,
                            onClick = { if (!working) visibilityDraft = option },
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            PrimaryButton(
                text = if (busy) s["profile.v6.edit.saving"] else s["profile.v6.edit.save"],
                onClick = {
                    if (!working && trimmedName.isNotEmpty()) {
                        onSave(
                            initial,
                            ProfileDraft(
                                displayName = trimmedName,
                                username = usernameDraft,
                                bio = bioDraft,
                                countryCode = countryDraft,
                                visibility = visibilityDraft,
                            ),
                        )
                    }
                },
                enabled = !working && trimmedName.isNotEmpty(),
            )
        }
    }
}

@Composable
private fun ProfileFieldBlock(
    label: String,
    content: @Composable () -> Unit,
) {
    val t = LocalTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        EText(text = label, style = TextStyles.Micro, color = t.colors.muted)
        content()
    }
}

private val EditAvatarSize = 64.dp
private val COMMON_COUNTRIES = listOf("ID", "CN", "SG", "MY", "US")

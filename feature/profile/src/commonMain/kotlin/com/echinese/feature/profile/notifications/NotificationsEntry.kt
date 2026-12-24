package com.echinese.feature.profile.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.StatusBadge
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlin.reflect.KClass

private data class NotifItem(
    val id: String,
    val tagKey: String,
    val tone: BadgeTone,
    val titleKey: String,
    val bodyKey: String,
    val ctaKey: String,
    val target: Route,
)

private val DefaultNotifications = listOf(
    NotifItem(
        id = "n-review",
        tagKey = "profile.notif.item1.tag",
        tone = BadgeTone.Gold,
        titleKey = "profile.notif.item1.title",
        bodyKey = "profile.notif.item1.body",
        ctaKey = "profile.notif.item1.cta",
        target = Route.MicroReviewRoute("due"),
    ),
    NotifItem(
        id = "n-exam",
        tagKey = "profile.notif.item2.tag",
        tone = BadgeTone.Exam,
        titleKey = "profile.notif.item2.title",
        bodyKey = "profile.notif.item2.body",
        ctaKey = "profile.notif.item2.cta",
        target = Route.BookRoute("papers"),
    ),
    NotifItem(
        id = "n-course",
        tagKey = "profile.notif.item3.tag",
        tone = BadgeTone.Brand,
        titleKey = "profile.notif.item3.title",
        bodyKey = "profile.notif.item3.body",
        ctaKey = "profile.notif.item3.cta",
        target = Route.CoursesSquareRoute,
    ),
)

/** Figma R-17 顶栏 🔔 通知中心页（[Route.NotificationsRoute]）。 */
class NotificationsEntry : ScreenEntry {
    override val route: KClass<out Route> = Route.NotificationsRoute::class
    override val fullScreen: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val t = LocalTokens.current
        val s = LocalStrings.current
        var readIds by remember { mutableStateOf(emptySet<String>()) }

        Column(
            Modifier
                .fillMaxSize()
                .background(t.colors.bg)
                .statusBarsPadding(),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(EIcons.ChevL, s["profile.notif.back"], nav::back)
                EText(
                    text = s["profile.notif.title"],
                    modifier = Modifier.weight(1f),
                    style = TextStyles.H2,
                    color = t.colors.ink,
                    maxLines = 1,
                )
                EText(
                    text = s["profile.notif.read_all"],
                    style = TextStyles.Micro,
                    color = t.colors.brandInk,
                    modifier = Modifier
                        .clickable(role = Role.Button) { readIds = DefaultNotifications.map { it.id }.toSet() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    maxLines = 1,
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = t.spacing.page, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(DefaultNotifications, key = { it.id }) { item ->
                    val unread = item.id !in readIds
                    ECard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            readIds = readIds + item.id
                            nav.back()
                            nav.go(item.target)
                        },
                        raised = unread,
                        padding = PaddingValues(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusBadge(text = s[item.tagKey], tone = item.tone)
                                if (unread) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(t.colors.bad))
                                }
                            }
                            EText(s[item.titleKey], style = TextStyles.Title, color = t.colors.ink)
                            EText(s[item.bodyKey], style = TextStyles.Small, color = t.colors.muted)
                            EText(s[item.ctaKey], style = TextStyles.Micro, color = t.colors.brandInk)
                        }
                    }
                }
            }
        }
    }
}

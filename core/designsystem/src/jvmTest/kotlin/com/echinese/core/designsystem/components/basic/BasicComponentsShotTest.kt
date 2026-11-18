package com.echinese.core.designsystem.components.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class BasicComponentsShotTest {
    @Test
    fun basicComponents() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(tokens = Skins.byId("jade"), strings = Strings("id", listOf(DesignStrings))) {
                    val c = LocalTokens.current.colors
                    Column(
                        Modifier.fillMaxSize().background(c.bg)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        EText("Chip", style = TextStyles.H2)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip("Gratis", tone = ChipTone.Free)
                            Chip("Premium", tone = ChipTone.Prem)
                            Chip("Menunggu guru", tone = ChipTone.Pend)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip("2/3", tone = ChipTone.Brand)
                            Chip("Selesai", tone = ChipTone.Grey)
                        }

                        SectionTitle("Progress")
                        LinearBar(0.07f)
                        LinearBar(0.45f)
                        LinearBar(0.9f)
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Column(Modifier.weight(1f)) {
                                EText("Kosakata", style = TextStyles.Title)
                                MiniBar(0.7f)
                            }
                            Column(Modifier.weight(1f)) {
                                EText("Mendengar", style = TextStyles.Title)
                                MiniBar(0.58f, height = 10.dp)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            RingProgress(0.6f)
                            EText("60%", style = TextStyles.Title)
                            RingProgress(0.9f)
                            EText("90%", style = TextStyles.Title)
                        }

                        SectionTitle("Kind badge")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            KindBadge("Kosakata baru")
                            KindBadge("Mendengar")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            KindBadge("Susun kalimat")
                            KindBadge("Menulis")
                        }

                        SectionTitle("Kartu")
                        ECard(Modifier.fillMaxWidth(), raised = true) {
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    EText("HSK 2", style = TextStyles.Title)
                                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                                        Chip("Premium", tone = ChipTone.Prem)
                                    }
                                }
                                MiniBar(0.45f)
                                EText("Sedang dipelajari · 45%", style = TextStyles.Small, color = c.muted)
                            }
                        }
                    }
                }
            }
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/basic_components.png")
    }
}

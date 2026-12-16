package com.isotjs.gainly.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Source
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.isotjs.gainly.data.AppSettings
import com.isotjs.gainly.data.ThemeMode

private enum class SectionTone {
    Primary,
    Secondary,
    Tertiary,
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun SectionTone.badgeShape(): Shape = when (this) {
    SectionTone.Primary -> MaterialShapes.Clover4Leaf.toShape()
    SectionTone.Secondary -> MaterialShapes.Cookie6Sided.toShape()
    SectionTone.Tertiary -> MaterialShapes.Cookie9Sided.toShape()
}

@Composable
private fun SectionTone.containerColor(): Color = when (this) {
    SectionTone.Primary -> MaterialTheme.colorScheme.primaryContainer
    SectionTone.Secondary -> MaterialTheme.colorScheme.secondaryContainer
    SectionTone.Tertiary -> MaterialTheme.colorScheme.tertiaryContainer
}

@Composable
private fun SectionTone.contentColor(): Color = when (this) {
    SectionTone.Primary -> MaterialTheme.colorScheme.onPrimaryContainer
    SectionTone.Secondary -> MaterialTheme.colorScheme.onSecondaryContainer
    SectionTone.Tertiary -> MaterialTheme.colorScheme.onTertiaryContainer
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onAutoApplyChange: (Boolean) -> Unit,
    onApplyWithoutNotificationChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onOpenDisclaimer: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        rememberTopAppBarState(),
    )

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = { DetailTopBar("Settings", onBack, scrollBehavior) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.widthIn(max = 1040.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SettingsSection("Appearance", Icons.Outlined.Palette, SectionTone.Primary) {
                    ThemeModeRow(settings.themeMode, onThemeModeChange)
                    SettingsDivider()
                    DynamicColorRow(settings.dynamicColor, onDynamicColorChange)
                }

                SettingsSection("Automation", Icons.Outlined.Bolt, SectionTone.Secondary) {
                    AutoApplyRow(settings.autoApply, onAutoApplyChange)
                    SettingsDivider()
                    ApplyWithoutNotificationRow(
                        checked = settings.applyWithoutNotification,
                        enabled = settings.autoApply,
                        onChange = onApplyWithoutNotificationChange,
                    )
                }

                SettingsSection("About", Icons.Outlined.Info, SectionTone.Tertiary) {
                    AboutRow(
                        "Disclaimer",
                        "Read before you use Gainly",
                        Icons.Outlined.Shield,
                        onOpenDisclaimer,
                    )
                    SettingsDivider()
                    AboutRow(
                        "About Gainly",
                        "Creator and attributions",
                        Icons.Outlined.Info,
                        onOpenAbout,
                    )
                    SettingsDivider()
                    AboutRow(
                        "GNU GPL v3.0",
                        "View license terms",
                        Icons.Outlined.Description,
                    ) {
                        uriHandler.openUri("https://www.gnu.org/licenses/gpl-3.0.html")
                    }
                    SettingsDivider()
                    AboutRow(
                        "Privacy policy",
                        "Data stored by Gainly",
                        Icons.Outlined.Description,
                    ) {
                        uriHandler.openUri("https://github.com/isotjs/gainly/blob/main/PRIVACY.md")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        rememberTopAppBarState(),
    )

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = { DetailTopBar("About Gainly", onBack, scrollBehavior) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.widthIn(max = 1040.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SettingsSection("Creator", Icons.Outlined.Person, SectionTone.Primary) {
                    AboutRow("isotjs", "Creator", Icons.Outlined.Person) {
                        uriHandler.openUri("https://ismailtiryaki.dev")
                    }
                }

                SettingsSection("References", Icons.Outlined.Source, SectionTone.Secondary) {
                    val projects = listOf(
                        Triple("usbDacVolumeAndroid", "polhdez", "https://github.com/polhdez/usbDacVolumeAndroid"),
                        Triple("libusbAndroidTest", "ibaiGorordo", "https://github.com/ibaiGorordo/libusbAndroidTest"),
                        Triple("DacVolumeFix", "DeveshTone", "https://github.com/DeveshTone/DacVolumeFix"),
                        Triple("soundapk", "ismailbrbr", "https://github.com/ismailbrbr/soundapk"),
                    )
                    projects.forEachIndexed { index, (title, subtitle, url) ->
                        if (index > 0) SettingsDivider()
                        AboutRow(title, subtitle, Icons.Outlined.Source) {
                            uriHandler.openUri(url)
                        }
                    }
                }

                Text(
                    text = "Gainly is a new Kotlin implementation. No source code is included from the projects listed above.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DetailTopBar(
    title: String,
    onBack: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    LargeFlexibleTopAppBar(
        title = {
            Text(text = title)
        },
        navigationIcon = {
            IconButton(
                onClick = onBack,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        scrollBehavior = scrollBehavior,
    )
}

@Composable
private fun SettingsSection(
    title: String,
    icon: ImageVector,
    tone: SectionTone,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(tone.badgeShape())
                    .background(tone.containerColor()),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tone.contentColor(),
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier.padding(vertical = 4.dp),
                content = content,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ThemeModeRow(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.SettingsBrightness,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "Theme",
                style = MaterialTheme.typography.bodyLarge,
            )
        }

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ThemeMode.entries.forEachIndexed { index, mode ->
                val isSelected = mode == selected
                val icon = when (mode) {
                    ThemeMode.SYSTEM -> Icons.Outlined.SettingsBrightness
                    ThemeMode.LIGHT -> Icons.Outlined.LightMode
                    ThemeMode.DARK -> Icons.Outlined.DarkMode
                }
                val label = when (mode) {
                    ThemeMode.SYSTEM -> "System"
                    ThemeMode.LIGHT -> "Light"
                    ThemeMode.DARK -> "Dark"
                }
                SegmentedButton(
                    selected = isSelected,
                    onClick = { onSelect(mode) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = ThemeMode.entries.size,
                    ),
                    icon = {
                        SegmentedButtonDefaults.Icon(
                            active = isSelected,
                            inactiveContent = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                                )
                            },
                        )
                    },
                ) {
                    Text(label)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DynamicColorRow(checked: Boolean, onChange: (Boolean) -> Unit) {
    val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    SettingsToggleRow(
        icon = Icons.Outlined.Palette,
        title = "Material You colours",
        supporting = if (supported) "Use the wallpaper palette." else "Requires Android 12 or later.",
        checked = checked && supported,
        onCheckedChange = onChange,
        enabled = supported,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AutoApplyRow(checked: Boolean, onChange: (Boolean) -> Unit) {
    SettingsToggleRow(
        icon = Icons.Outlined.Bolt,
        title = "Apply on DAC connect",
        supporting = "Reapplies the last saved level when that DAC reconnects. Apply a level manually on each DAC first.",
        checked = checked,
        onCheckedChange = onChange,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ApplyWithoutNotificationRow(
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    SettingsToggleRow(
        icon = Icons.Outlined.NotificationsOff,
        title = "Apply without notification",
        supporting = "Reapplies the saved level silently, without posting a notification.",
        checked = checked,
        onCheckedChange = onChange,
        enabled = enabled,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    supporting: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val rowColors = ListItemDefaults.colors(
        containerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        leadingContentColor = MaterialTheme.colorScheme.primary,
        supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    ListItem(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        enabled = enabled,
        shapes = cardRowShapes(),
        leadingContent = {
            Icon(icon, contentDescription = null)
        },
        trailingContent = {
            GainlySwitch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
            )
        },
        supportingContent = {
            Text(
                text = supporting,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        colors = rowColors,
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun GainlySwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    enabled: Boolean,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        thumbContent = {
            Icon(
                imageVector = if (checked) Icons.Filled.Check else Icons.Filled.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize),
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AboutRow(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    ListItem(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shapes = cardRowShapes(),
        colors = ListItemDefaults.colors(
            containerColor = Color.Transparent,
            leadingContentColor = MaterialTheme.colorScheme.primary,
            trailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        leadingContent = {
            Icon(icon, contentDescription = null)
        },
        supportingContent = subtitle?.let {
            {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        trailingContent = {
            Icon(Icons.Outlined.ChevronRight, contentDescription = null)
        },
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 56.dp, end = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun cardRowShapes(): ListItemShapes {
    val shape = MaterialTheme.shapes.extraLarge
    return ListItemDefaults.shapes(
        shape = shape,
        selectedShape = shape,
        pressedShape = shape,
        focusedShape = shape,
        hoveredShape = shape,
        draggedShape = shape,
    )
}


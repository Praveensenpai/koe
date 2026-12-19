package com.paisen.koe.ui.feature.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisen.koe.domain.provider.GroqCatalog
import com.paisen.koe.domain.provider.LanguageFamily
import com.paisen.koe.service.KoeForegroundService
import com.paisen.koe.service.PermissionChecks
import com.paisen.koe.ui.designsystem.Dimens
import com.paisen.koe.ui.designsystem.LinearColors
import com.paisen.koe.ui.designsystem.LinearPrimaryButton
import com.paisen.koe.ui.designsystem.LinearTheme
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf

/** User actions on Step 4 of onboarding (Languages & Scripts). */
sealed interface OnboardingLanguageEvent {
    data class ToggleFamily(val family: LanguageFamily) : OnboardingLanguageEvent
    data class SelectScript(val family: LanguageFamily, val useRoman: Boolean) : OnboardingLanguageEvent
    data object StartKoe : OnboardingLanguageEvent
}

/** Route wiring OnboardingViewModel to OnboardingLanguageScreen. */
@Composable
fun OnboardingLanguageRoute(
    viewModel: OnboardingViewModel,
    onCompleted: () -> Unit,
) {
    val state by viewModel.permState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            if (effect is OnboardingEffect.ProceedToHome) {
                val perms = PermissionChecks.current(context)
                if (perms.microphoneGranted && perms.overlayGranted) {
                    KoeForegroundService.start(context)
                }
                onCompleted()
            }
        }
    }

    OnboardingLanguageScreen(
        selectedLanguages = state.selectedLanguages,
        onEvent = { event ->
            when (event) {
                is OnboardingLanguageEvent.ToggleFamily ->
                    viewModel.onToggleLanguageFamily(event.family)
                is OnboardingLanguageEvent.SelectScript ->
                    viewModel.onSelectFamilyScript(event.family, event.useRoman)
                OnboardingLanguageEvent.StartKoe -> viewModel.onFinishOnboarding()
            }
        },
    )
}

/** Step 4 of onboarding: large Wispr Flow-style multi-select language & script picker. */
@Composable
fun OnboardingLanguageScreen(
    selectedLanguages: ImmutableSet<String>,
    onEvent: (OnboardingLanguageEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LinearColors.Canvas)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = Dimens.lg, vertical = Dimens.md),
            verticalArrangement = Arrangement.spacedBy(Dimens.sm),
        ) {
            item(key = "header") {
                LanguagePageHeader()
            }
            items(items = GroqCatalog.languageFamilies, key = { it.id }) { family ->
                LanguageFamilyCard(
                    family = family,
                    selected = family.isSelected(selectedLanguages),
                    useRoman = family.isRomanSelected(selectedLanguages),
                    onToggle = { onEvent(OnboardingLanguageEvent.ToggleFamily(family)) },
                    onSelectScript = { roman ->
                        onEvent(OnboardingLanguageEvent.SelectScript(family, roman))
                    },
                )
            }
        }
        LanguageFooterBar(
            selectedLanguages = selectedLanguages,
            onStart = { onEvent(OnboardingLanguageEvent.StartKoe) },
        )
    }
}

@Composable
private fun LanguagePageHeader(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = Dimens.xs),
        verticalArrangement = Arrangement.spacedBy(Dimens.xs),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
        ) {
            Icon(
                imageVector = Icons.Rounded.Language,
                contentDescription = null,
                tint = LinearColors.PrimaryHover,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "Step 4 of 4 · Languages",
                style = MaterialTheme.typography.labelMedium,
                color = LinearColors.PrimaryHover,
            )
        }
        Text(
            text = "What languages do you speak?",
            style = MaterialTheme.typography.headlineMedium,
            color = LinearColors.Ink,
        )
        Text(
            text = "Pick as many as you want. Non-English scripts let you choose English letters or native script.",
            style = MaterialTheme.typography.bodyMedium,
            color = LinearColors.InkSubtle,
        )
    }
}

@Composable
private fun LanguageFamilyCard(
    family: LanguageFamily,
    selected: Boolean,
    useRoman: Boolean,
    onToggle: () -> Unit,
    onSelectScript: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.radiusLg),
        color = if (selected) LinearColors.Surface2 else LinearColors.Surface1,
        border = BorderStroke(
            Dimens.hairline,
            if (selected) LinearColors.Primary else LinearColors.Hairline,
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LanguageCardHeader(
                title = family.title,
                subtitle = family.subtitle,
                selected = selected,
                onClick = onToggle,
            )
            AnimatedVisibility(visible = selected && family.hasScriptChoice) {
                ScriptSubPicker(
                    romanLabel = family.romanLabel ?: "English letters",
                    nativeLabel = family.nativeScriptLabel ?: family.title,
                    useRoman = useRoman,
                    onSelectScript = onSelectScript,
                )
            }
        }
    }
}

@Composable
private fun LanguageCardHeader(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = Dimens.md, vertical = Dimens.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = LinearColors.Ink,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = LinearColors.InkSubtle,
            )
        }
        Icon(
            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = if (selected) "$title selected" else "Select $title",
            tint = if (selected) LinearColors.PrimaryHover else LinearColors.InkTertiary,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun ScriptSubPicker(
    romanLabel: String,
    nativeLabel: String,
    useRoman: Boolean,
    onSelectScript: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = Dimens.md, end = Dimens.md, bottom = Dimens.md),
        verticalArrangement = Arrangement.spacedBy(Dimens.xs),
    ) {
        HorizontalDivider(color = LinearColors.Hairline)
        Text(
            text = "Output style",
            style = MaterialTheme.typography.labelSmall,
            color = LinearColors.InkSubtle,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
        ) {
            ScriptOptionTile(
                title = romanLabel,
                subtitle = "English letters",
                selected = useRoman,
                onClick = { onSelectScript(true) },
                modifier = Modifier.weight(1f),
            )
            ScriptOptionTile(
                title = nativeLabel,
                subtitle = "Native script",
                selected = !useRoman,
                onClick = { onSelectScript(false) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ScriptOptionTile(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .heightIn(min = Dimens.touchTarget)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(Dimens.radiusMd),
        color = if (selected) LinearColors.Surface3 else LinearColors.Canvas,
        border = BorderStroke(
            Dimens.hairline,
            if (selected) LinearColors.PrimaryHover else LinearColors.HairlineStrong,
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = Dimens.sm, vertical = Dimens.xs),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) LinearColors.Ink else LinearColors.InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = LinearColors.InkSubtle,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LanguageFooterBar(
    selectedLanguages: ImmutableSet<String>,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(LinearColors.Canvas),
    ) {
        HorizontalDivider(color = LinearColors.Hairline)
        Column(
            modifier = Modifier.padding(horizontal = Dimens.lg, vertical = Dimens.md),
            verticalArrangement = Arrangement.spacedBy(Dimens.xs),
        ) {
            Text(
                text = "Selected: ${GroqCatalog.formatLanguageList(selectedLanguages)}",
                style = MaterialTheme.typography.bodySmall,
                color = LinearColors.InkSubtle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            LinearPrimaryButton(
                text = "Start Using Koe",
                onClick = onStart,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingLanguagePreview() {
    LinearTheme {
        OnboardingLanguageScreen(
            selectedLanguages = persistentSetOf("auto", "hinglish", "kn"),
            onEvent = {},
        )
    }
}

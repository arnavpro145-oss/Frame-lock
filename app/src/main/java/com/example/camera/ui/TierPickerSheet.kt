package com.example.camera.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.camera.model.LensCapabilityChoice
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedCharcoal
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.WarmAmberGold

@Composable
fun InitialLensSetupScreen(
    selectedChoice: LensCapabilityChoice,
    onConfirmChoice: (LensCapabilityChoice) -> Unit,
    modifier: Modifier = Modifier
) {
    var stagedChoice by remember(selectedChoice) { mutableStateOf(selectedChoice) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_camera_hero_1796108025319),
                    contentDescription = stringResource(R.string.cd_hero_optics),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    ObsidianBackground.copy(alpha = 0.88f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.labelLarge,
                        color = WarmAmberGold
                    )
                    Text(
                        text = stringResource(R.string.lens_setup_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Text(
                text = stringResource(R.string.lens_setup_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LensChoiceCards(
                selectedChoice = stagedChoice,
                onChoiceTapped = { stagedChoice = it }
            )

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = { onConfirmChoice(stagedChoice) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("confirm_lens_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WarmAmberGold,
                    contentColor = ObsidianBackground
                )
            ) {
                Text(
                    text = stringResource(R.string.lens_setup_continue),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LensChoiceBottomSheet(
    selectedChoice: LensCapabilityChoice,
    onSelectChoice: (LensCapabilityChoice) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CharcoalSurface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.lens_sheet_title),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = stringResource(R.string.lens_sheet_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LensChoiceCards(
                selectedChoice = selectedChoice,
                onChoiceTapped = onSelectChoice
            )
        }
    }
}

@Composable
private fun LensChoiceCards(
    selectedChoice: LensCapabilityChoice,
    onChoiceTapped: (LensCapabilityChoice) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LensOptionCard(
            title = stringResource(R.string.lens_no_title),
            description = stringResource(R.string.lens_no_desc),
            icon = Icons.Filled.PhotoCamera,
            selected = selectedChoice == LensCapabilityChoice.STANDARD_SINGLE,
            testTag = "lens_card_no",
            onClick = { onChoiceTapped(LensCapabilityChoice.STANDARD_SINGLE) }
        )
        LensOptionCard(
            title = stringResource(R.string.lens_yes_title),
            description = stringResource(R.string.lens_yes_desc),
            icon = Icons.Filled.ZoomIn,
            selected = selectedChoice == LensCapabilityChoice.OPTICAL_ZOOM,
            testTag = "lens_card_yes",
            onClick = { onChoiceTapped(LensCapabilityChoice.OPTICAL_ZOOM) }
        )
    }
}

@Composable
private fun LensOptionCard(
    title: String,
    description: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) AmberContainer.copy(alpha = 0.70f) else ElevatedCharcoal,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) WarmAmberGold else SubtleBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) WarmAmberGold else CharcoalSurface,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) ObsidianBackground else WarmAmberGold,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = WarmAmberGold,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

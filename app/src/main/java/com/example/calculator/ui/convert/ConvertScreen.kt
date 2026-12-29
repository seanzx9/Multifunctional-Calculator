package com.example.calculator.ui.convert

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.calculator.R
import com.example.calculator.domain.convert.UnitDomainConverter.Category
import com.example.calculator.domain.convert.UnitDomainConverter.UnitSpec
import com.example.calculator.ui.common.GroupingOutputTransformation
import com.example.calculator.ui.common.PlatformFeedback
import com.example.calculator.ui.common.SubtleClearIconButton
import com.example.calculator.ui.theme.CalculatorTheme
import java.util.Locale

private val CATEGORY_ROWS = listOf(
    listOf(Category.TEMPERATURE, Category.ANGLE, Category.MASS),
    listOf(Category.LENGTH, Category.AREA, Category.VOLUME),
    listOf(Category.SPEED, Category.TIME, Category.CURRENCY)
)

@Composable
fun ConvertRoute(
    viewModel: ConvertViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    ConvertScreen(
        state = state,
        onCategorySelected = {
            PlatformFeedback.tap(context)
            viewModel.onCategorySelected(it)
        },
        onFromUnitSelected = viewModel::onFromUnitSelected,
        onToUnitSelected = viewModel::onToUnitSelected,
        onInput1Changed = viewModel::onInput1Changed,
        onInput2Changed = viewModel::onInput2Changed,
        onRetryCurrencyRates = viewModel::onRetryCurrencyRates,
        onCopyValue = { label, value ->
            PlatformFeedback.copyToClipboard(context, label, value)
        },
        modifier = modifier
    )
}

@Composable
fun ConvertScreen(
    state: ConvertUiState,
    onCategorySelected: (Category) -> Unit,
    onFromUnitSelected: (UnitSpec) -> Unit,
    onToUnitSelected: (UnitSpec) -> Unit,
    onInput1Changed: (String) -> Unit,
    onInput2Changed: (String) -> Unit,
    onRetryCurrencyRates: () -> Unit,
    onCopyValue: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val showStatusBanner = state.category == Category.CURRENCY &&
        state.currencyStatus != CurrencyStatus.LIVE &&
        state.currencyStatus != CurrencyStatus.NONE

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        if (showStatusBanner) {
            CurrencyStatusBanner(
                status = state.currencyStatus,
                onRetry = onRetryCurrencyRates,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            )
        }

        ConversionInputSection(
            value = state.input1,
            selectedUnit = state.fromUnit,
            units = state.units,
            unitLabel = stringResource(R.string.from_unit),
            onValueChange = onInput1Changed,
            onUnitSelected = onFromUnitSelected,
            onCopyValue = {
                if (state.input1.isNotEmpty()) onCopyValue(state.fromUnit.displayName, state.input1)
            },
            onDone = { focusManager.clearFocus() }
        )

        ConversionInputSection(
            value = state.input2,
            selectedUnit = state.toUnit,
            units = state.units,
            unitLabel = stringResource(R.string.to_unit),
            onValueChange = onInput2Changed,
            onUnitSelected = onToUnitSelected,
            onCopyValue = {
                if (state.input2.isNotEmpty()) onCopyValue(state.toUnit.displayName, state.input2)
            },
            onDone = { focusManager.clearFocus() }
        )

        Spacer(modifier = Modifier.height(2.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CATEGORY_ROWS.forEach { rowCategories ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowCategories.forEach { category ->
                        CategoryTile(
                            category = category,
                            selected = state.category == category,
                            onClick = { onCategorySelected(category) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrencyStatusBanner(
    status: CurrencyStatus,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.semantics {
            liveRegion = LiveRegionMode.Polite
        },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (status == CurrencyStatus.LOADING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }
                val messageRes = when (status) {
                    CurrencyStatus.LOADING -> R.string.currency_rates_loading
                    CurrencyStatus.CACHED_OFFLINE -> R.string.currency_rates_cached
                    CurrencyStatus.UNAVAILABLE -> R.string.currency_rates_offline
                    CurrencyStatus.LIVE, CurrencyStatus.NONE -> R.string.currency_rates_loading
                }
                Text(
                    text = stringResource(messageRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            if (status != CurrencyStatus.LOADING) {
                TextButton(onClick = onRetry) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.retry))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConversionInputSection(
    value: String,
    selectedUnit: UnitSpec,
    units: List<UnitSpec>,
    unitLabel: String,
    onValueChange: (String) -> Unit,
    onUnitSelected: (UnitSpec) -> Unit,
    onCopyValue: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val locale = remember(configuration) { configuration.locales[0] ?: Locale.getDefault() }
    val groupingTransformation = remember(locale) { GroupingOutputTransformation(locale) }
    val valueContentDescription = stringResource(R.string.a11y_value_in_unit, selectedUnit.displayName)
    val copyDescription = stringResource(R.string.a11y_copy_unit_value, selectedUnit.displayName)
    val clearDescription = stringResource(R.string.a11y_clear_value)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = it }
            ) {
                OutlinedTextField(
                    value = selectedUnit.displayName,
                    onValueChange = {},
                    readOnly = true,
                    shape = RoundedCornerShape(14.dp),
                    label = { Text(unitLabel) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    units.forEach { unit ->
                        DropdownMenuItem(
                            text = { Text(unit.displayName) },
                            onClick = {
                                onUnitSelected(unit)
                                expanded = false
                            }
                        )
                    }
                }
            }

            val valueState = rememberTextFieldState(value)
            val currentValue by rememberUpdatedState(value)
            val currentOnValueChange by rememberUpdatedState(onValueChange)
            var valueEditTick by remember { mutableIntStateOf(0) }
            LaunchedEffect(value, valueEditTick) {
                if (valueState.text.toString() != value) {
                    valueState.setTextAndPlaceCursorAtEnd(value)
                }
            }
            LaunchedEffect(valueState) {
                snapshotFlow { valueState.text.toString() }.collect { next ->
                    if (next != currentValue) {
                        currentOnValueChange(next)
                        valueEditTick++
                    }
                }
            }
            OutlinedTextField(
                state = valueState,
                lineLimits = TextFieldLineLimits.SingleLine,
                shape = RoundedCornerShape(14.dp),
                textStyle = if (value.length > 15) {
                    MaterialTheme.typography.headlineSmall.copy(
                        textAlign = TextAlign.End,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    MaterialTheme.typography.headlineMedium.copy(
                        textAlign = TextAlign.End,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                outputTransformation = groupingTransformation,
                trailingIcon = if (value.isNotEmpty()) {
                    {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SubtleClearIconButton(
                                onClick = {
                                    PlatformFeedback.tap(context)
                                    onValueChange("")
                                },
                                contentDescription = clearDescription,
                                modifier = Modifier.size(48.dp)
                            )
                            IconButton(
                                onClick = onCopyValue,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_copy),
                                    contentDescription = copyDescription,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                onKeyboardAction = { onDone() },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = valueContentDescription
                    }
            )
        }
    }
}

@Composable
private fun CategoryTile(
    category: Category,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val shape = RoundedCornerShape(16.dp)

    Surface(
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
            .heightIn(min = 78.dp)
            .clip(shape)
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(category.iconRes()),
                contentDescription = null,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(category.labelRes()),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@StringRes
private fun Category.labelRes(): Int = when (this) {
    Category.TEMPERATURE -> R.string.temperature
    Category.ANGLE -> R.string.angle
    Category.MASS -> R.string.mass
    Category.LENGTH -> R.string.length
    Category.AREA -> R.string.area
    Category.VOLUME -> R.string.volume
    Category.SPEED -> R.string.speed
    Category.TIME -> R.string.time
    Category.CURRENCY -> R.string.currency
}

@DrawableRes
private fun Category.iconRes(): Int = when (this) {
    Category.TEMPERATURE -> R.drawable.ic_cat_temperature
    Category.ANGLE -> R.drawable.ic_cat_angle
    Category.MASS -> R.drawable.ic_cat_mass
    Category.LENGTH -> R.drawable.ic_cat_length
    Category.AREA -> R.drawable.ic_cat_area
    Category.VOLUME -> R.drawable.ic_cat_volume
    Category.SPEED -> R.drawable.ic_cat_speed
    Category.TIME -> R.drawable.ic_cat_time
    Category.CURRENCY -> R.drawable.ic_cat_currency
}

@Preview(name = "Unit Converter Light")
@Composable
private fun ConvertScreenPreview() {
    CalculatorTheme(darkTheme = false) {
        ConvertScreen(
            state = ConvertUiState(
                input1 = "70",
                input2 = "21.11"
            ),
            onCategorySelected = {},
            onFromUnitSelected = {},
            onToUnitSelected = {},
            onInput1Changed = {},
            onInput2Changed = {},
            onRetryCurrencyRates = {},
            onCopyValue = { _, _ -> }
        )
    }
}

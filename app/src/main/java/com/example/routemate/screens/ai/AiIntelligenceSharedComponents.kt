package com.example.routemate.screens.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.routemate.models.AppSettingsState
import com.example.routemate.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AiPalette {
    val DeepNavy: Color @Composable get() = if (AppSettingsState.isDarkMode) DarkTextPrimary else Color(0xFF0F1E3D)
    val HeaderBg: Color @Composable get() = if (AppSettingsState.isDarkMode) DarkSurface else Color(0xFF0F1E3D)
    val PageBg: Color @Composable get() = if (AppSettingsState.isDarkMode) DarkBackground else Color(0xFFF3F7FB)
    val CardBg: Color @Composable get() = if (AppSettingsState.isDarkMode) DarkSurface else Color.White
    val CardBorder: Color @Composable get() = if (AppSettingsState.isDarkMode) DarkBorder else Color(0xFFDCE6F2)
    val InputBg: Color @Composable get() = if (AppSettingsState.isDarkMode) DarkSurfaceVariant else Color(0xFFF8FBFF)
    val OceanBlue: Color @Composable get() = if (AppSettingsState.isDarkMode) Color(0xFF16D9E8) else Color(0xFF087BCE)
    val TealPrimary = Color(0xFF079BB5)
    val CyanAccent = Color(0xFF16D9E8)
    val IceBg: Color @Composable get() = if (AppSettingsState.isDarkMode) DarkSurfaceVariant else Color(0xFFECF5FF)
    val Emerald = Color(0xFF15803D)
    val Amber = Color(0xFFD97706)
    val Danger = Color(0xFFDC2626)
    val MutedText: Color @Composable get() = if (AppSettingsState.isDarkMode) DarkTextSecondary else Color(0xFF5B6E8A)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiModuleTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = Color(0xFFBBD3F2),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = if (AppSettingsState.isDarkMode) DarkSurface else Color(0xFF0F1E3D)
        )
    )
}

@Composable
fun AiSectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = AiPalette.CardBg,
        border = BorderStroke(1.dp, AiPalette.CardBorder),
        shadowElevation = 3.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!title.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (icon != null) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(AiPalette.OceanBlue.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = null, tint = AiPalette.OceanBlue, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = AiPalette.DeepNavy
                    )
                }
            }
            content()
        }
    }
}

@Composable
fun AiFieldHeader(
    label: String,
    required: Boolean = false,
    optionalLabel: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label.uppercase(Locale.getDefault()),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = AiPalette.DeepNavy.copy(alpha = 0.85f)
            )
            if (required) {
                Text(
                    text = " *",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = AiPalette.Danger
                )
            }
        }
        if (optionalLabel) {
            Text(
                text = "Optional",
                fontSize = 10.sp,
                color = AiPalette.MutedText,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun AiLabeledInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    modifier: Modifier = Modifier,
    required: Boolean = false,
    optionalLabel: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    supportingText: String? = null
) {
    Column(modifier = modifier) {
        AiFieldHeader(label = label, required = required, optionalLabel = optionalLabel)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = placeholder,
                    fontSize = 13.sp,
                    color = AiPalette.MutedText.copy(alpha = 0.75f)
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = AiPalette.OceanBlue,
                    modifier = Modifier.size(20.dp)
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = AiPalette.InputBg,
                unfocusedContainerColor = AiPalette.InputBg,
                focusedBorderColor = AiPalette.OceanBlue,
                unfocusedBorderColor = AiPalette.CardBorder,
                focusedTextColor = AiPalette.DeepNavy,
                unfocusedTextColor = AiPalette.DeepNavy
            ),
            modifier = Modifier.fillMaxWidth()
        )
        if (!supportingText.isNullOrBlank()) {
            Text(
                text = supportingText,
                fontSize = 11.sp,
                color = AiPalette.MutedText,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiDatePickerField(
    label: String,
    selectedDate: String,
    onDateSelected: (String) -> Unit,
    placeholder: String = "Select travel date",
    required: Boolean = false,
    optionalLabel: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        AiFieldHeader(label = label, required = required, optionalLabel = optionalLabel)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { showDialog = true },
            shape = RoundedCornerShape(14.dp),
            color = AiPalette.InputBg,
            border = BorderStroke(
                1.dp,
                if (selectedDate.isNotBlank()) AiPalette.OceanBlue else AiPalette.CardBorder
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = AiPalette.OceanBlue, modifier = Modifier.size(20.dp))
                Text(
                    text = selectedDate.ifBlank { placeholder },
                    fontSize = 14.sp,
                    color = if (selectedDate.isNotBlank()) AiPalette.DeepNavy else AiPalette.MutedText.copy(alpha = 0.75f),
                    fontWeight = if (selectedDate.isNotBlank()) FontWeight.Medium else FontWeight.Normal,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = AiPalette.MutedText)
            }
        }
    }

    if (showDialog) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val formatted = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
                            onDateSelected(formatted)
                        }
                        showDialog = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiTimePickerField(
    label: String,
    selectedTime: String,
    onTimeSelected: (String) -> Unit,
    placeholder: String = "Select departure time",
    required: Boolean = false,
    optionalLabel: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        AiFieldHeader(label = label, required = required, optionalLabel = optionalLabel)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { showDialog = true },
            shape = RoundedCornerShape(14.dp),
            color = AiPalette.InputBg,
            border = BorderStroke(
                1.dp,
                if (selectedTime.isNotBlank()) AiPalette.OceanBlue else AiPalette.CardBorder
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.Schedule, contentDescription = null, tint = AiPalette.OceanBlue, modifier = Modifier.size(20.dp))
                Text(
                    text = selectedTime.ifBlank { placeholder },
                    fontSize = 14.sp,
                    color = if (selectedTime.isNotBlank()) AiPalette.DeepNavy else AiPalette.MutedText.copy(alpha = 0.75f),
                    fontWeight = if (selectedTime.isNotBlank()) FontWeight.Medium else FontWeight.Normal,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = AiPalette.MutedText)
            }
        }
    }

    if (showDialog) {
        val timeState = rememberTimePickerState(is24Hour = true)
        AlertDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        onTimeSelected(String.format(Locale.US, "%02d:%02d", timeState.hour, timeState.minute))
                        showDialog = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("Cancel") }
            },
            text = { TimePicker(state = timeState) }
        )
    }
}

@Composable
fun AiMonthPickerField(
    label: String,
    selectedMonth: String,
    onMonthSelected: (String) -> Unit,
    placeholder: String = "Select travel month",
    required: Boolean = false,
    optionalLabel: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }
    val months = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        AiFieldHeader(label = label, required = required, optionalLabel = optionalLabel)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { showDialog = true },
            shape = RoundedCornerShape(14.dp),
            color = AiPalette.InputBg,
            border = BorderStroke(
                1.dp,
                if (selectedMonth.isNotBlank()) AiPalette.OceanBlue else AiPalette.CardBorder
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = AiPalette.OceanBlue, modifier = Modifier.size(20.dp))
                Text(
                    text = selectedMonth.ifBlank { placeholder },
                    fontSize = 14.sp,
                    color = if (selectedMonth.isNotBlank()) AiPalette.DeepNavy else AiPalette.MutedText.copy(alpha = 0.75f),
                    fontWeight = if (selectedMonth.isNotBlank()) FontWeight.Medium else FontWeight.Normal,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = AiPalette.MutedText)
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Select Travel Month", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    months.chunked(3).forEach { rowMonths ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowMonths.forEach { m ->
                                val isSelected = selectedMonth.equals(m, ignoreCase = true)
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onMonthSelected(m)
                                            showDialog = false
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) AiPalette.OceanBlue else AiPalette.IceBg,
                                    border = BorderStroke(1.dp, if (isSelected) AiPalette.OceanBlue else AiPalette.CardBorder)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = m.take(3),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isSelected) Color.White else AiPalette.DeepNavy
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (optionalLabel && selectedMonth.isNotBlank()) {
                    TextButton(onClick = { onMonthSelected(""); showDialog = false }) { Text("Clear") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("Close") }
            }
        )
    }
}

data class AiOptionItem(
    val value: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun AiSelectableOptionGrid(
    label: String,
    options: List<AiOptionItem>,
    selectedValue: String,
    onSelect: (String) -> Unit,
    required: Boolean = false,
    optionalLabel: Boolean = false,
    columns: Int = 2
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        AiFieldHeader(label = label, required = required, optionalLabel = optionalLabel)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.chunked(columns).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { opt ->
                        val isSelected = selectedValue == opt.value
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelect(opt.value) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) AiPalette.OceanBlue.copy(alpha = 0.12f) else AiPalette.InputBg,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) AiPalette.OceanBlue else AiPalette.CardBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = opt.icon,
                                    contentDescription = null,
                                    tint = if (isSelected) AiPalette.OceanBlue else AiPalette.MutedText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = opt.label,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) AiPalette.OceanBlue else AiPalette.DeepNavy,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = AiPalette.OceanBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    repeat(columns - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
fun AiPrimaryActionButton(
    text: String,
    icon: ImageVector,
    isLoading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        modifier = modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = AiPalette.OceanBlue,
            disabledContainerColor = AiPalette.CardBorder
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Text("Analysing...", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        } else {
            Icon(icon, contentDescription = null, tint = if (enabled) Color.White else AiPalette.MutedText, modifier = Modifier.size(19.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                color = if (enabled) Color.White else AiPalette.MutedText,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
fun AiResultMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = AiPalette.DeepNavy
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = AiPalette.IceBg,
        border = BorderStroke(1.dp, AiPalette.CardBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, fontSize = 11.sp, color = AiPalette.MutedText, fontWeight = FontWeight.Medium)
            Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = valueColor)
        }
    }
}

@Composable
fun AiPillBadge(
    text: String,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(50),
        modifier = modifier.wrapContentWidth()
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun AiFeedbackBanner(
    errorMessage: String?,
    successMessage: String? = null,
    onRetry: (() -> Unit)? = null,
    onDismiss: () -> Unit = {}
) {
    if (!errorMessage.isNullOrBlank()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = AiPalette.Danger.copy(alpha = 0.1f),
            border = BorderStroke(1.dp, AiPalette.Danger.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = AiPalette.Danger)
                Spacer(Modifier.width(8.dp))
                Text(errorMessage, color = AiPalette.Danger, fontSize = 13.sp, modifier = Modifier.weight(1f))
                if (onRetry != null) {
                    TextButton(onClick = onRetry) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Retry", fontSize = 12.sp)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Dismiss", fontSize = 12.sp) }
            }
        }
    } else if (!successMessage.isNullOrBlank()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = AiPalette.Emerald.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, AiPalette.Emerald.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(successMessage, color = AiPalette.Emerald, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("OK", fontSize = 12.sp) }
            }
        }
    }
}

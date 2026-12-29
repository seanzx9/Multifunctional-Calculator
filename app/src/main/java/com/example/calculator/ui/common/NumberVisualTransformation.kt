package com.example.calculator.ui.common

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.example.calculator.domain.common.NumberFormatter
import java.util.Locale

/**
 * Formats integer runs with locale grouping separators (and optional zero-width operator
 * line-break hints) while keeping the underlying editable text canonical.
 */
class GroupingVisualTransformation(
    private val locale: Locale = Locale.getDefault(),
    private val insertOperatorBreaks: Boolean = false
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val mapped = NumberFormatter.formatExpressionWithMapping(
            raw = raw,
            locale = locale,
            insertOperatorBreaks = insertOperatorBreaks
        )
        val rawToTransformed = mapped.rawToTransformed
        val transformedToRaw = mapped.transformedToRaw
        val transformedMax = mapped.text.length
        val rawMax = raw.length

        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val safeOffset = offset.coerceIn(0, rawMax)
                return rawToTransformed[safeOffset].coerceIn(0, transformedMax)
            }

            override fun transformedToOriginal(offset: Int): Int {
                val safeOffset = offset.coerceIn(0, transformedMax)
                return transformedToRaw[safeOffset].coerceIn(0, rawMax)
            }
        }

        return TransformedText(AnnotatedString(mapped.text), offsetMapping)
    }
}

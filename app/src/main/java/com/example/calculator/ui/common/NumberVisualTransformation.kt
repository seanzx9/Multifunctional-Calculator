package com.example.calculator.ui.common

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.insert
import com.example.calculator.domain.common.NumberFormatter
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Formats integer runs with locale grouping separators (and optional zero-width operator
 * line-break hints) while keeping the underlying editable text canonical.
 */
class GroupingOutputTransformation(
    private val locale: Locale = Locale.getDefault(),
    private val insertOperatorBreaks: Boolean = false
) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        val raw = asCharSequence().toString()
        if (raw.isEmpty()) return

        val groupSep = DecimalFormatSymbols.getInstance(locale).groupingSeparator.toString()
        var inserted = 0
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch in '0'..'9') {
                val start = i
                var end = i
                while (end < raw.length && raw[end] in '0'..'9') {
                    end++
                }
                val shouldGroup = (end - start >= 4) &&
                    !NumberFormatter.isFractionalOrExponent(raw, start)
                if (shouldGroup) {
                    for (j in start until end) {
                        val remaining = end - 1 - j
                        if (remaining > 0 && remaining % 3 == 0) {
                            insert(j + 1 + inserted, groupSep)
                            inserted++
                        }
                    }
                }
                i = end
            } else {
                if (insertOperatorBreaks && NumberFormatter.shouldInsertBreakBefore(raw, i)) {
                    insert(i + inserted, "\u200B")
                    inserted++
                }
                i++
            }
        }
    }
}

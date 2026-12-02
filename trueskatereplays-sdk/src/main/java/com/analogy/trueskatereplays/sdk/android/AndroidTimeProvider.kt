package com.analogy.trueskatereplays.sdk.android

import com.analogy.trueskatereplays.sdk.core.TimeProvider

class AndroidTimeProvider : TimeProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

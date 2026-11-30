package com.analogy.clipdeck.sdk.android

import com.analogy.clipdeck.sdk.core.TimeProvider

class AndroidTimeProvider : TimeProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

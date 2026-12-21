package com.assistivetouch.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Receives plain text shared from any app (share sheet → GlassKit) and
 * hands it to MainActivity, which pops the "process with…" tool chooser.
 * v1.8.0 — research: ACTION_SEND + text/plain intent-filter with
 * CATEGORY_DEFAULT; we forward instead of processing inline so the tool
 * UI stays in one place.
 */
class ShareActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = intent?.getStringExtra(Intent.EXTRA_TEXT)
            ?: intent?.getStringExtra(Intent.EXTRA_PROCESS_TEXT)
        if (!text.isNullOrBlank()) {
            Toolbox.pendingInput = text
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            )
        }
        finish()
    }
}

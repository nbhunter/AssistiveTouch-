package com.assistivetouch.app

import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory
import com.assistivetouch.app.util.Ui
import com.assistivetouch.app.util.UpdateChecker
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * About page: the developer's live GitHub profile (name, bio, avatar,
 * stats) fetched from api.github.com with an offline fallback, plus the
 * app's version/license card. v1.6.0.
 */
class AboutActivity : AppCompatActivity() {

    private lateinit var nameText: TextView
    private lateinit var bioText: TextView
    private lateinit var avatar: ImageView
    private lateinit var reposStat: LinearLayout
    private lateinit var followersStat: LinearLayout
    private lateinit var followingStat: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scroll = ScrollView(this)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(32))
        }
        scroll.addView(page)
        setContentView(scroll)

        // Back row (iOS style)
        val backRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            setOnClickListener { finish() }
            setPadding(0, dp(4), 0, dp(16))
        }
        backRow.addView(TextView(this).apply {
            text = "‹ " + getString(R.string.action_back)
            textSize = 17f
            setTextColor(color(R.color.ios_blue))
        })
        page.addView(backRow)

        // Profile card
        val card = card()
        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(28), dp(20), dp(20))
        }

        avatar = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(96), dp(96))
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(color(R.color.separator))
        }
        inner.addView(avatar)

        nameText = TextView(this).apply {
            text = getString(R.string.about_loading)
            textSize = 22f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(color(R.color.label_primary))
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, 0)
        }
        inner.addView(nameText)

        bioText = TextView(this).apply {
            text = getString(R.string.about_dev_bio_default)
            textSize = 14f
            setTextColor(color(R.color.label_secondary))
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, 0)
        }
        inner.addView(bioText)

        // Stats row
        val stats = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(4))
        }
        reposStat = statBlock(getString(R.string.about_repos), "—")
        followersStat = statBlock(getString(R.string.about_followers), "—")
        followingStat = statBlock(getString(R.string.about_following), "—")
        stats.addView(reposStat)
        stats.addView(followersStat)
        stats.addView(followingStat)
        inner.addView(stats)

        // Open profile button
        val openBtn = TextView(this).apply {
            text = getString(R.string.about_open_profile)
            textSize = 15f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(color(R.color.white))
            gravity = Gravity.CENTER
            setBackgroundColor(color(R.color.ios_blue))
            setPadding(dp(16), dp(12), dp(16), dp(12))
            isClickable = true
            setOnClickListener {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PROFILE_URL)))
                } catch (_: Throwable) {
                    // no browser
                }
            }
        }
        inner.addView(openBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(18) })

        card.addView(inner)
        page.addView(card)

        // App info card
        val infoCard = card().apply { orientation = LinearLayout.VERTICAL }
        infoCard.addView(infoRow(getString(R.string.app_name), appVersion()))
        infoCard.addView(infoRow(getString(R.string.about_license), "MIT"))
        infoCard.addView(infoRow(
            getString(R.string.about_github),
            "github.com/nbhunter",
        ))
        page.addView(infoCard)

        loadProfile()
    }

    private fun loadProfile() {
        UpdateChecker.background({
            val cached = prefsCache()
            var data: JSONObject? = cached?.let {
                try { JSONObject(it) } catch (_: Throwable) { null }
            }
            val fresh = fetchProfile()
            if (fresh != null) {
                data = fresh
                try { getSharedPreferences("about", MODE_PRIVATE).edit()
                    .putString("profile", fresh.toString()).apply() } catch (_: Throwable) {}
            }
            runOnUiThread {
                if (data != null) render(data!!) else renderFallback()
            }
        }, {})
    }

    /** Offline with no cache: static identity, dashes for the stats. */
    private fun renderFallback() {
        nameText.text = "nbhunter"
        bioText.text = getString(R.string.about_dev_bio_default)
        setStat(reposStat, "—")
        setStat(followersStat, "—")
        setStat(followingStat, "—")
    }

    /** The stat block's first child is the bold value TextView. */
    private fun setStat(block: LinearLayout, value: String) {
        (block.getChildAt(0) as? TextView)?.text = value
    }

    private fun fetchProfile(): JSONObject? {
        val conn = URL("https://api.github.com/users/nbhunter").openConnection() as HttpURLConnection
        return try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            if (conn.responseCode != 200) return null
            JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        } catch (_: Throwable) {
            null
        } finally {
            conn.disconnect()
        }
    }

    private fun prefsCache(): String? =
        try { getSharedPreferences("about", MODE_PRIVATE).getString("profile", null) }
        catch (_: Throwable) { null }

    private fun render(data: JSONObject) {
        val login = data.optString("login", "nbhunter")
        val name = data.optString("name").ifBlank { login }
        nameText.text = name + "\n@" + login
        val bio = data.optString("bio").ifBlank {
            getString(R.string.about_dev_bio_default)
        }
        bioText.text = bio
        setStat(reposStat, data.optInt("public_repos").toString())
        setStat(followersStat, data.optInt("followers").toString())
        setStat(followingStat, data.optInt("following").toString())

        val avatarUrl = data.optString("avatar_url")
        if (avatarUrl.isNotBlank()) loadAvatar(avatarUrl)
    }

    private fun loadAvatar(url: String) {
        UpdateChecker.background({
            try {
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 15_000
                conn.readTimeout = 15_000
                val bytes = conn.inputStream.use { it.readBytes() }
                conn.disconnect()
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@background
                runOnUiThread {
                    val rounded = RoundedBitmapDrawableFactory.create(resources, bmp)
                    rounded.cornerRadius = 48f * resources.displayMetrics.density
                    rounded.isCircular = true
                    avatar.setImageDrawable(rounded)
                }
            } catch (_: Throwable) {
                // keep placeholder tint
            }
        }, {})
    }

    private fun statBlock(label: String, value: String): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(this@AboutActivity).apply {
                textSize = 18f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                setTextColor(color(R.color.label_primary))
                gravity = Gravity.CENTER
                this.text = value
                tag = "value"
            })
            addView(TextView(this@AboutActivity).apply {
                textSize = 12f
                setTextColor(color(R.color.label_secondary))
                gravity = Gravity.CENTER
                text = label
            })
        }

    private fun infoRow(title: String, value: String): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            addView(TextView(this@AboutActivity).apply {
                text = title
                textSize = 16f
                setTextColor(color(R.color.label_primary))
            })
            addView(TextView(this@AboutActivity).apply {
                text = value
                textSize = 14f
                setTextColor(color(R.color.label_secondary))
                gravity = Gravity.END
            }, LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f,
            ))
        }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundResource(R.drawable.bg_card)
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        lp.topMargin = dp(12)
        layoutParams = lp
    }

    private fun appVersion(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
    } catch (_: Throwable) {
        "?"
    }

    private fun color(res: Int): Int =
        androidx.core.content.ContextCompat.getColor(this, res)

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density + 0.5f).toInt()

    companion object {
        private const val PROFILE_URL = "https://github.com/nbhunter"
    }
}

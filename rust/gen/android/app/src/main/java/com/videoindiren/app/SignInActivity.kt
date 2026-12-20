package com.videoindiren.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File

class SignInActivity : AppCompatActivity() {
  private val hosts = linkedSetOf<String>()
  private lateinit var webView: WebView
  private lateinit var urlInput: EditText
  private lateinit var progressBar: ProgressBar

  @SuppressLint("SetJavaScriptEnabled")
  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)

    val rawTarget = intent.getStringExtra(EXTRA_URL)?.trim().orEmpty()
    val target = if (rawTarget.isNotEmpty()) Uri.parse(normalizeUrl(rawTarget)) else Uri.EMPTY
    target.host?.let { hosts.add(it) }

    val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val barBg = if (dark) Color.parseColor("#17171a") else Color.parseColor("#f6f6f7")
    val fieldBg = if (dark) Color.parseColor("#222227") else Color.WHITE
    val fieldStroke = if (dark) Color.parseColor("#3a3a44") else Color.parseColor("#cfd0dc")
    val ink = if (dark) Color.parseColor("#ededf0") else Color.parseColor("#1a1a1f")
    val inkMuted = if (dark) Color.parseColor("#9a9aa6") else Color.parseColor("#5c5c68")
    val accent = Color.parseColor("#6c5ce7")
    val density = resources.displayMetrics.density
    fun dp(v: Int) = (v * density).toInt()

    webView = WebView(this)
    val cookies = CookieManager.getInstance()
    cookies.setAcceptCookie(true)
    cookies.setAcceptThirdPartyCookies(webView, true)
    webView.settings.apply {
      javaScriptEnabled = true
      domStorageEnabled = true
      javaScriptCanOpenWindowsAutomatically = true
      // Sites like Google refuse sign-in from user agents that admit to being a WebView.
      userAgentString = cleanUserAgent(userAgentString)
    }

    progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
      max = 100
      progress = 0
      visibility = View.INVISIBLE
      layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3))
    }

    val closeBtn = Button(this).apply {
      text = "✕"
      setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
      setTextColor(inkMuted)
      background = null
      minWidth = 0
      minimumWidth = 0
      setPadding(dp(10), 0, dp(10), 0)
      contentDescription = "Kapat"
      setOnClickListener {
        setResult(Activity.RESULT_CANCELED)
        finish()
      }
    }

    urlInput = EditText(this).apply {
      hint = "Site adresi (ör. instagram.com)"
      setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
      setTextColor(ink)
      setHintTextColor(inkMuted)
      isSingleLine = true
      setSelectAllOnFocus(true)
      inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
      imeOptions = EditorInfo.IME_ACTION_GO
      background = GradientDrawable().apply {
        setColor(fieldBg)
        cornerRadius = dp(8).toFloat()
        setStroke(dp(1), fieldStroke)
      }
      setPadding(dp(10), dp(8), dp(10), dp(8))
      layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply {
        marginEnd = dp(8)
      }
      setOnEditorActionListener { _, actionId, event ->
        val enter = event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN
        if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE || enter) {
          navigateTo(text.toString())
          true
        } else {
          false
        }
      }
    }

    val saveBtn = Button(this).apply {
      text = "Kaydet"
      isAllCaps = false
      setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
      setTextColor(Color.WHITE)
      minWidth = 0
      minimumWidth = 0
      setPadding(dp(14), 0, dp(14), 0)
      background = GradientDrawable().apply {
        setColor(accent)
        cornerRadius = dp(8).toFloat()
      }
      layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38))
      setOnClickListener { finishWithCookies() }
    }

    val topRow = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
      setPadding(dp(4), dp(8), dp(10), dp(4))
      addView(closeBtn)
      addView(urlInput)
      addView(saveBtn)
    }

    val hintRow = TextView(this).apply {
      text = "Siteye giriş yapın, ardından Kaydet'e dokunun"
      setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
      setTextColor(inkMuted)
      setPadding(dp(14), 0, dp(14), dp(6))
    }

    val header = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setBackgroundColor(barBg)
      addView(topRow)
      addView(hintRow)
      addView(progressBar)
    }

    val root = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setBackgroundColor(barBg)
      addView(header)
      addView(webView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
    }

    ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
      val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
      view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
      WindowInsetsCompat.CONSUMED
    }
    setContentView(root)

    webView.webChromeClient = object : WebChromeClient() {
      override fun onProgressChanged(view: WebView, newProgress: Int) {
        progressBar.progress = newProgress
        progressBar.visibility = if (newProgress in 1..99) View.VISIBLE else View.INVISIBLE
      }
    }

    webView.webViewClient = object : WebViewClient() {
      override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val scheme = request.url.scheme?.lowercase()
        // Keep app deep links (intent://, instagram://, vnd.youtube://) from breaking sign-in.
        if (scheme != "http" && scheme != "https") return true
        request.url.host?.let { hosts.add(it) }
        return false
      }

      override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        Uri.parse(url).host?.let { hosts.add(it) }
        if (!urlInput.hasFocus()) urlInput.setText(url)
      }

      override fun onPageFinished(view: WebView, url: String) {
        Uri.parse(url).host?.let { hosts.add(it) }
        if (!urlInput.hasFocus()) urlInput.setText(url)
      }
    }

    onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
      override fun handleOnBackPressed() {
        if (webView.canGoBack()) {
          webView.goBack()
        } else {
          setResult(Activity.RESULT_CANCELED)
          finish()
        }
      }
    })

    val initial = startUrl(target)
    urlInput.setText(initial)
    webView.loadUrl(initial)
  }

  private fun navigateTo(raw: String) {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return
    val url = normalizeUrl(trimmed)
    Uri.parse(url).host?.let { hosts.add(it) }
    urlInput.clearFocus()
    val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    imm?.hideSoftInputFromWindow(urlInput.windowToken, 0)
    webView.loadUrl(url)
  }

  private fun finishWithCookies() {
    CookieManager.getInstance().flush()
    webView.url?.let { Uri.parse(it).host?.let { host -> hosts.add(host) } }
    val path = intent.getStringExtra(EXTRA_PATH)
    val count = if (path != null) exportCookies(hosts, File(path)) else 0
    if (count == 0) {
      Toast.makeText(this, "Bu siteden çerez bulunamadı. Giriş yaptıktan sonra tekrar deneyin.", Toast.LENGTH_SHORT).show()
      return
    }
    setResult(Activity.RESULT_OK)
    finish()
  }

  override fun onDestroy() {
    webView.destroy()
    super.onDestroy()
  }

  companion object {
    const val EXTRA_URL = "url"
    const val EXTRA_PATH = "path"
    private const val YEAR_SECONDS = 365L * 24 * 60 * 60
    private const val HTTP_ONLY = "#HttpOnly_"
    private val WEBVIEW_VERSION = Regex("""Version/\d+\.\d+\s+""")

    private fun cleanUserAgent(ua: String): String =
      ua.replace("; wv", "").replace(WEBVIEW_VERSION, "")

    private fun normalizeUrl(raw: String): String {
      val trimmed = raw.trim()
      return if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
        trimmed
      } else {
        "https://$trimmed"
      }
    }

    private fun isYouTube(host: String) =
      host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com")

    private fun startUrl(target: Uri): String {
      val host = target.host?.takeIf { it.isNotBlank() } ?: return "https://m.youtube.com/"
      if (isYouTube(host)) {
        return "https://accounts.google.com/ServiceLogin?service=youtube&continue=" +
          Uri.encode("https://m.youtube.com/")
      }
      val path = target.encodedPath.orEmpty()
      if (path.contains("login", ignoreCase = true) || path.contains("signin", ignoreCase = true) || path.contains("sign-in", ignoreCase = true)) {
        return target.toString()
      }
      return "https://$host/"
    }

    private fun expandRelatedHosts(hosts: Set<String>): Set<String> {
      val expanded = linkedSetOf<String>()
      for (raw in hosts) {
        val host = raw.lowercase().trimStart('.')
        if (host.isEmpty()) continue
        expanded.add(host)
        when {
          isYouTube(host) -> expanded.addAll(listOf("youtube.com", "m.youtube.com", "www.youtube.com", "google.com", "accounts.google.com"))
          host == "x.com" || host.endsWith(".x.com") -> expanded.add("twitter.com")
          host == "twitter.com" || host.endsWith(".twitter.com") -> expanded.add("x.com")
          host == "instagram.com" || host.endsWith(".instagram.com") -> expanded.addAll(listOf("www.instagram.com", "i.instagram.com"))
          host == "tiktok.com" || host.endsWith(".tiktok.com") -> expanded.addAll(listOf("www.tiktok.com", "m.tiktok.com"))
          host == "reddit.com" || host.endsWith(".reddit.com") -> expanded.addAll(listOf("www.reddit.com", "old.reddit.com"))
        }
      }
      return expanded
    }

    // Each host is exported under every parent domain so cookies set for m.youtube.com's
    // parent also reach www.youtube.com, where yt-dlp asks for them.
    fun exportCookies(hosts: Set<String>, file: File): Int {
      val domains = expandRelatedHosts(hosts).flatMap { host ->
        val labels = host.split('.')
        (0 until labels.size - 1).map { labels.drop(it).joinToString(".") }
      }.distinct().sortedBy { it.length }

      val manager = CookieManager.getInstance()
      val expiry = System.currentTimeMillis() / 1000 + YEAR_SECONDS
      val writtenFor = HashMap<String, MutableList<String>>()
      val lines = mutableListOf<String>()
      for (domain in domains) {
        val raw = manager.getCookie("https://$domain") ?: continue
        for (part in raw.split(';')) {
          val pair = part.trim()
          val split = pair.indexOf('=')
          if (split <= 0) continue
          val prior = writtenFor.getOrPut(pair) { mutableListOf() }
          if (prior.any { domain == it || domain.endsWith(".$it") }) continue
          prior.add(domain)
          val name = pair.substring(0, split)
          val value = pair.substring(split + 1)
          lines.add(".$domain\tTRUE\t/\tTRUE\t$expiry\t$name\t$value")
        }
      }
      if (lines.isEmpty()) return 0

      val replaced = domains.toSet()
      val kept = if (file.isFile) {
        file.readLines().filter { line ->
          val cookie = line.removePrefix(HTTP_ONLY)
          val domain = cookie.substringBefore('\t').trimStart('.')
          !cookie.startsWith("#") && cookie.isNotBlank() && domain !in replaced
        }
      } else {
        emptyList()
      }
      file.parentFile?.mkdirs()
      file.writeText((listOf("# Netscape HTTP Cookie File") + kept + lines).joinToString("\n", postfix = "\n"))
      return lines.size
    }
  }
}

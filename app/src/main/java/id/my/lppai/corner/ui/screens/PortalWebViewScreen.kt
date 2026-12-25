package id.my.lppai.corner.ui.screens

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxSize
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import id.my.lppai.corner.NotificationHelper
import id.my.lppai.corner.PortalUrl
import java.util.concurrent.atomic.AtomicBoolean

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PortalWebViewScreen(
    webViewHolder: PortalWebViewHolder,
    onRequestFileChooser: (ValueCallback<Array<Uri>>, Intent) -> Boolean,
    onRequestLocationPermission: (String?, GeolocationPermissions.Callback?) -> Unit,
    onRequestCameraPermission: (PermissionRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    key(webViewHolder.generation) { AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { context ->
            // Pakai ulang WebView yang sama agar halaman dan isian tidak hilang saat pindah tab
            webViewHolder.rootLayout?.let { existing ->
                (existing.parent as? ViewGroup)?.removeView(existing)
                return@AndroidView existing
            }

            val rootLayout = FrameLayout(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }

            val swipeRefreshLayout = SwipeRefreshLayout(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }

            val webView = WebView(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            swipeRefreshLayout.addView(webView)
            swipeRefreshLayout.setOnRefreshListener { webView.reload() }
            rootLayout.addView(swipeRefreshLayout)

            val progressBar = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    12
                ).apply { gravity = Gravity.TOP }
                max = 100
                visibility = View.GONE
            }
            rootLayout.addView(progressBar)

            val errorLayout = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.WHITE)
                visibility = View.GONE
            }

            val errorText = TextView(context).apply {
                text = "Gagal memuat halaman.\nPeriksa koneksi internet Anda."
                textSize = 16f
                setTextColor(android.graphics.Color.DKGRAY)
                setPadding(32, 32, 32, 32)
                gravity = Gravity.CENTER
            }
            errorLayout.addView(errorText)

            val retryButton = Button(context).apply {
                text = "Coba Lagi"
                setOnClickListener {
                    errorLayout.visibility = View.GONE
                    swipeRefreshLayout.isRefreshing = true
                    webView.reload()
                }
            }
            errorLayout.addView(retryButton)
            rootLayout.addView(errorLayout)

            webViewHolder.webView = webView
            webViewHolder.errorLayout = errorLayout
            webViewHolder.rootLayout = rootLayout

            configureWebView(
                webViewHolder = webViewHolder,
                context = context,
                webView = webView,
                swipeRefreshLayout = swipeRefreshLayout,
                progressBar = progressBar,
                errorLayout = errorLayout,
                onRequestFileChooser = onRequestFileChooser,
                onRequestLocationPermission = onRequestLocationPermission,
                onRequestCameraPermission = onRequestCameraPermission
            )

            webView.loadUrl(webViewHolder.initialUrl)
            rootLayout
        }
    ) }
}

class PortalWebViewHolder {
    var webView: WebView? = null
    var errorLayout: LinearLayout? = null
    var rootLayout: FrameLayout? = null
    var initialUrl: String = PortalUrl.HOME
        private set

    /** Naik setiap WebView harus dibuat baru, sehingga tab Portal memasang yang baru. */
    var generation by mutableIntStateOf(0)
        private set

    /** Proses WebView mati: WebView lama tidak bisa dipakai lagi, buat baru dan buka [url]. */
    fun recreate(url: String) {
        destroy()
        initialUrl = url
        generation++
    }

    /** Membuka [url] sekarang, atau saat tab Portal pertama kali ditampilkan. */
    fun load(url: String) {
        val current = webView
        if (current == null) {
            initialUrl = url
        } else {
            errorLayout?.visibility = View.GONE
            current.loadUrl(url)
        }
    }

    fun destroy() {
        rootLayout?.let { (it.parent as? ViewGroup)?.removeView(it) }
        webView?.let {
            (it.parent as? ViewGroup)?.removeView(it)
            it.destroy()
        }
        webView = null
        errorLayout = null
        rootLayout = null
    }

    fun canGoBack(): Boolean = webView?.canGoBack() == true

    fun goBack() {
        if (errorLayout?.visibility == View.VISIBLE) {
            errorLayout?.visibility = View.GONE
        }
        webView?.goBack()
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun configureWebView(
    webViewHolder: PortalWebViewHolder,
    context: Context,
    webView: WebView,
    swipeRefreshLayout: SwipeRefreshLayout,
    progressBar: ProgressBar,
    errorLayout: LinearLayout,
    onRequestFileChooser: (ValueCallback<Array<Uri>>, Intent) -> Boolean,
    onRequestLocationPermission: (String?, GeolocationPermissions.Callback?) -> Unit,
    onRequestCameraPermission: (PermissionRequest) -> Unit,
) {
    webView.settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        setGeolocationEnabled(true)
        mediaPlaybackRequiresUserGesture = false
        useWideViewPort = true
        loadWithOverviewMode = true
        setSupportZoom(true)
        builtInZoomControls = true
        displayZoomControls = false
        allowFileAccess = true
        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
    }

    val cookieManager = CookieManager.getInstance()
    cookieManager.setAcceptCookie(true)
    cookieManager.setAcceptThirdPartyCookies(webView, true)

    // Dibaca dari thread JavaScript, sedangkan webView.url hanya boleh dibaca di main thread
    val isPortalPage = AtomicBoolean(false)
    webView.addJavascriptInterface(object {
        @JavascriptInterface
        fun getFcmToken(): String =
            if (isPortalPage.get()) NotificationHelper.getSavedToken(context).orEmpty() else ""
    }, "AndroidApp")

    webView.webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val url = request?.url?.toString() ?: return false
            if (PortalUrl.isTrusted(url)) {
                return false
            }
            val upgradedUrl = PortalUrl.toTrustedOrNull(url)
            if (upgradedUrl != null && request.isForMainFrame) {
                view?.loadUrl(upgradedUrl)
                return true
            }
            return try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                true
            } catch (_: ActivityNotFoundException) {
                // Jangan pernah memuat alamat di luar portal di dalam WebView ini
                Toast.makeText(context, "Tidak ada aplikasi untuk membuka tautan ini.", Toast.LENGTH_LONG).show()
                true
            }
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            isPortalPage.set(PortalUrl.isTrusted(url))
            if (!swipeRefreshLayout.isRefreshing) {
                progressBar.visibility = View.VISIBLE
                progressBar.progress = 0
            }
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            progressBar.visibility = View.GONE
            swipeRefreshLayout.isRefreshing = false
            CookieManager.getInstance().flush()
        }

        /** Tanpa ini Android ikut menutup seluruh aplikasi saat proses WebView mati (mis. memori penuh). */
        @RequiresApi(Build.VERSION_CODES.O)
        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
            // Halaman yang membuat proses rusak jangan dibuka ulang; mulai lagi dari beranda portal
            val lastUrl = view?.url?.takeIf { detail?.didCrash() == false && PortalUrl.isTrusted(it) }
            webViewHolder.recreate(lastUrl ?: PortalUrl.HOME)
            return true
        }

        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
            super.onReceivedError(view, request, error)
            if (request?.isForMainFrame == true) {
                errorLayout.visibility = View.VISIBLE
                progressBar.visibility = View.GONE
                swipeRefreshLayout.isRefreshing = false
            }
        }
    }

    webView.webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            super.onProgressChanged(view, newProgress)
            if (!swipeRefreshLayout.isRefreshing) {
                progressBar.progress = newProgress
                if (newProgress == 100) {
                    progressBar.visibility = View.GONE
                }
            }
        }

        override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback?) {
            if (PortalUrl.isTrusted(origin)) {
                onRequestLocationPermission(origin, callback)
            } else {
                callback?.invoke(origin, false, false)
            }
        }

        override fun onPermissionRequest(request: PermissionRequest?) {
            if (request == null) return
            if (PortalUrl.isTrusted(request.origin?.toString())) {
                onRequestCameraPermission(request)
            } else {
                request.deny()
            }
        }

        override fun onShowFileChooser(
            webView: WebView?,
            filePathCallback: ValueCallback<Array<Uri>>?,
            fileChooserParams: FileChooserParams?,
        ): Boolean {
            if (filePathCallback == null) return false
            val intent = fileChooserParams?.createIntent() ?: return false
            return onRequestFileChooser(filePathCallback, intent)
        }
    }

    webView.setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
        startDownload(context, url, userAgent, contentDisposition, mimetype)
    }
}

private fun startDownload(
    context: Context,
    url: String,
    userAgent: String?,
    contentDisposition: String?,
    mimetype: String?,
) {
    // DownloadManager hanya mendukung http/https; blob: dan data: akan melempar exception
    if (!URLUtil.isNetworkUrl(url)) {
        Toast.makeText(context, "Jenis unduhan ini belum didukung di aplikasi. Silakan unduh lewat browser.", Toast.LENGTH_LONG).show()
        return
    }
    try {
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimetype)
        val request = DownloadManager.Request(Uri.parse(url)).apply {
            setMimeType(mimetype)
            CookieManager.getInstance().getCookie(url)?.let { addRequestHeader("cookie", it) }
            userAgent?.let { addRequestHeader("User-Agent", it) }
            setDescription("Mengunduh file...")
            setTitle(fileName)
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            } else {
                // Android 7-9: folder Download publik butuh izin penyimpanan, folder aplikasi tidak
                setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
            }
        }
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        dm.enqueue(request)
        Toast.makeText(context, "Mengunduh file...", Toast.LENGTH_LONG).show()
    } catch (_: Exception) {
        Toast.makeText(context, "Gagal memulai unduhan.", Toast.LENGTH_LONG).show()
    }
}

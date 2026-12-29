package app.studyo.android

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.areNavigationBarsVisible
import androidx.compose.foundation.layout.areStatusBarsVisible
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.delay

/**
 * 5.74: telefonun gezinme tuşları (geri · ana ekran · son uygulamalar).
 * KÖK NEDEN ("tuşları yukarı çekince uygulamanın düğmelerini kapatıyor"): çubuk "geçici" kipte açılıyordu; Android bu kipte uygulamaya
 * yer bildirmez, çubuk içeriğin üstüne biner. Artık yer bildiren kip kullanılır (alt menü navigationBars payıyla yukarı çıkar) ve
 * geçici kipin yaptığı kendiliğinden kapanma burada yapılır.
 * KÖK NEDEN 2 ("işim yokken tuşlar açılıyor"): açılır menü ve pencereler ayrı penceredir, odak onlara geçince sistem çubukları geri
 * getirir → CubukKapali. Alt menüyü kaydırırken kenardan başlayan kısa/yatay hareketler de çubuğu açar → kazaMi.
 */
object AltCubuk {
    const val SURE = 3500L
    private var x0 = 0f; private var y0 = 0f
    private var acikBasladi = false; private var alttan = false; private var kaza = false; private var birakma = 0L
    var basili = false; private set

    /** Çubuğu isteyerek çekmek: yukarı doğru ve uzun. Kısa ya da daha çok yana giden hareket menüye dokunmadır (px, yoğunluk). */
    fun kazaMi(yana: Float, yukari: Float, yog: Float): Boolean = yukari < 36f * yog || kotlin.math.abs(yana) > yukari

    private fun acik(v: View) = ViewCompat.getRootWindowInsets(v)?.isVisible(WindowInsetsCompat.Type.navigationBars()) == true
    private fun klavye(v: View) = ViewCompat.getRootWindowInsets(v)?.isVisible(WindowInsetsCompat.Type.ime()) == true

    fun dokunus(ev: MotionEvent, v: View, gizle: () -> Unit) {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> { basili = true; x0 = ev.x; y0 = ev.y; acikBasladi = acik(v); kaza = false
                alttan = y0 > v.height - 60 * v.resources.displayMetrics.density }
            MotionEvent.ACTION_UP -> { basili = false; birakma = SystemClock.uptimeMillis()
                kaza = !acikBasladi && alttan && kazaMi(ev.x - x0, y0 - ev.y, v.resources.displayMetrics.density)
                if ((acikBasladi || kaza) && acik(v) && !klavye(v)) v.postDelayed({ if (!basili) gizle() }, 250) }   // önce dokunuş işlensin, sonra kapansın
            MotionEvent.ACTION_CANCEL -> { basili = false; kaza = false }
        }
    }
    fun azOnceKaza() = !basili && kaza && SystemClock.uptimeMillis() - birakma < 500
}

/** Açılan çubuklar kullanılmazsa kapanır ve uygulama yine tam ekran olur (klavye açıkken beklenir). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CubukOtoGizle(gizle: () -> Unit) {
    val acik = WindowInsets.areNavigationBarsVisible || WindowInsets.areStatusBarsVisible
    val klavye = WindowInsets.isImeVisible
    val g by rememberUpdatedState(gizle)
    LaunchedEffect(acik, klavye) {
        while (acik && !klavye) {
            delay(if (AltCubuk.azOnceKaza()) 250 else AltCubuk.SURE)
            while (AltCubuk.basili) delay(200)
            g()
        }
    }
}

/** Açılır menü / pencere içine konur: o pencere sistem çubuklarını geri getirmesin. */
@Suppress("DEPRECATION")
@Composable
fun CubukKapali() {
    val v = LocalView.current
    DisposableEffect(v) {
        val gizle: () -> Unit = {
            if (android.os.Build.VERSION.SDK_INT >= 30) v.windowInsetsController?.apply {
                systemBarsBehavior = android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(android.view.WindowInsets.Type.systemBars())
            } else v.systemUiVisibility = v.systemUiVisibility or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        }
        val d = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(w: View) { gizle() }
            override fun onViewDetachedFromWindow(w: View) {}
        }
        if (v.isAttachedToWindow) gizle() else v.addOnAttachStateChangeListener(d)
        onDispose { v.removeOnAttachStateChangeListener(d) }
    }
}

// Uygulamanın bütün menü ve pencereleri bu üçünden geçer (aynı paket adı, material3.* yıldızlı içe aktarmanın önüne geçer).
@Composable
fun DropdownMenu(expanded: Boolean, onDismissRequest: () -> Unit, modifier: Modifier = Modifier, containerColor: Color = MenuDefaults.containerColor,
                 content: @Composable ColumnScope.() -> Unit) =
    androidx.compose.material3.DropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest, modifier = modifier, containerColor = containerColor) { CubukKapali(); content() }

@Composable
fun AlertDialog(onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit, modifier: Modifier = Modifier, dismissButton: @Composable (() -> Unit)? = null,
                title: @Composable (() -> Unit)? = null, text: @Composable (() -> Unit)? = null, containerColor: Color = AlertDialogDefaults.containerColor) =
    androidx.compose.material3.AlertDialog(onDismissRequest = onDismissRequest, confirmButton = { CubukKapali(); confirmButton() }, modifier = modifier,
        dismissButton = dismissButton, title = title, text = text, containerColor = containerColor)

@Composable
fun Dialog(onDismissRequest: () -> Unit, properties: DialogProperties = DialogProperties(), content: @Composable () -> Unit) =
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismissRequest, properties = properties) { CubukKapali(); content() }
